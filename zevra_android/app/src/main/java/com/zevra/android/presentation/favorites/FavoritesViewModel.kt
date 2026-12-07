package com.zevra.android.presentation.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zevra.android.domain.model.Business
import com.zevra.android.domain.repository.AuthRepository
import com.zevra.android.domain.repository.CityRepository
import com.zevra.android.domain.repository.FavoriteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FavoriteBusinessItem(
    val business: Business,
    val distanceKm: Double? = null
)

data class FavoritesUiState(
    val isLoading: Boolean = true,
    val favoriteBusinesses: List<FavoriteBusinessItem> = emptyList(),
    val preferredCityName: String = "Tất cả khu vực",
    val errorMessage: String? = null
)

@HiltViewModel
class FavoritesViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val cityRepository: CityRepository,
    private val favoriteRepository: FavoriteRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(FavoritesUiState())
    val uiState: StateFlow<FavoritesUiState> = _uiState.asStateFlow()

    init {
        observeCity()
        observeAuthAndLoad()
    }

    private fun observeCity() {
        viewModelScope.launch {
            combine(
                cityRepository.preferredCityId,
                cityRepository.observeCities()
            ) { cityId, cities ->
                cities.firstOrNull { it.id == cityId }?.name ?: "Tất cả khu vực"
            }.collect { cityName ->
                _uiState.update { it.copy(preferredCityName = cityName) }
            }
        }
    }

    private fun observeAuthAndLoad() {
        viewModelScope.launch {
            authRepository.currentUser
                .map { it?.id }
                .distinctUntilChanged()
                .collect { userId ->
                    if (userId == null) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                favoriteBusinesses = emptyList(),
                                errorMessage = null
                            )
                        }
                    } else {
                        loadFavorites()
                    }
                }
        }
    }

    fun refresh() {
        loadFavorites()
    }

    fun retry() {
        loadFavorites()
    }

    private fun loadFavorites() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            favoriteRepository.getFavoriteBusinesses(page = 0, size = 100)
                .onSuccess { page ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            favoriteBusinesses = page.items.map { biz -> FavoriteBusinessItem(business = biz) },
                            errorMessage = null
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Không thể tải danh sách yêu thích."
                        )
                    }
                }
        }
    }

    fun removeFavorite(businessId: String) {
        viewModelScope.launch {
            val user = authRepository.currentUser.first() ?: return@launch
            favoriteRepository.removeFavorite(user.id, businessId)
                .onSuccess {
                    _uiState.update { state ->
                        state.copy(
                            favoriteBusinesses = state.favoriteBusinesses.filterNot { it.business.id == businessId }
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(errorMessage = err.message ?: "Không thể bỏ yêu thích.")
                    }
                }
        }
    }
}
