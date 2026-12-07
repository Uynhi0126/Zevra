package com.zevra.android.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zevra.android.domain.model.AppNotification
import com.zevra.android.domain.model.Business
import com.zevra.android.domain.model.Category
import com.zevra.android.domain.model.City
import com.zevra.android.domain.model.DomainType
import com.zevra.android.domain.model.Service
import com.zevra.android.domain.model.User
import com.zevra.android.domain.repository.AuthRepository
import com.zevra.android.domain.repository.BusinessRepository
import com.zevra.android.domain.repository.CityRepository
import com.zevra.android.domain.repository.FavoriteRepository
import com.zevra.android.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val user: User? = null,
    val selectedCity: City = City(0, "Tất cả khu vực", "ALL", "VN", true),
    val beautyCategories: List<Category> = emptyList(),
    val diningCategories: List<Category> = emptyList(),
    val popularServices: List<Pair<Business, Service>> = emptyList(),
    val popularBusinesses: List<Business> = emptyList(),
    val recommendedBusinesses: List<Business> = emptyList(),
    val allBusinesses: List<Business> = emptyList(),
    val totalBusinesses: Long = 0L,
    val currentPage: Int = 0,
    val hasMore: Boolean = false,
    val favoriteIds: Set<String> = emptySet(),
    val notifications: List<AppNotification> = emptyList(),
    val unreadNotificationCount: Int = 0,
    val actionMessage: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val cityRepository: CityRepository,
    private val businessRepository: BusinessRepository,
    private val favoriteRepository: FavoriteRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var currentCityId: Int = 0

    init {
        observeStaticStreams()
        observeCityChanges()
        observeFavorites()
    }

    private fun observeStaticStreams() {
        viewModelScope.launch {
            combine(
                authRepository.currentUser,
                settingsRepository.notifications
            ) { user, notifications -> user to notifications }
                .collect { (user, notifications) ->
                    val previousUserId = _uiState.value.user?.id
                    _uiState.update {
                        it.copy(
                            user = user,
                            notifications = notifications,
                            unreadNotificationCount = notifications.count { n -> n.isUnread }
                        )
                    }
                    if (user != null && user.id != previousUserId) {
                        favoriteRepository.refreshFavorites()
                    }
                }
        }
    }

    private fun observeFavorites() {
        viewModelScope.launch {
            favoriteRepository.observeFavoriteBusinessIds("").collect { favIds ->
                _uiState.update { it.copy(favoriteIds = favIds) }
            }
        }
    }

    private fun observeCityChanges() {
        viewModelScope.launch {
            combine(
                cityRepository.preferredCityId,
                cityRepository.observeCities()
            ) { cityId, cities ->
                cities.firstOrNull { it.id == cityId } ?: cities.first()
            }.distinctUntilChanged().collect { city ->
                currentCityId = city.id
                _uiState.update { it.copy(selectedCity = city) }
                loadMarketplace(reset = true, city = city)
            }
        }
    }

    fun retry() {
        loadMarketplace(reset = true, city = _uiState.value.selectedCity)
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || !state.hasMore) return
        loadMarketplace(reset = false, city = state.selectedCity)
    }

    private fun loadMarketplace(reset: Boolean, city: City) {
        viewModelScope.launch {
            val nextPage = if (reset) 0 else _uiState.value.currentPage + 1
            val provinceParam = if (city.id == 0) null else city.name

            _uiState.update {
                if (reset) {
                    it.copy(isLoading = true, errorMessage = null)
                } else {
                    it.copy(isLoadingMore = true, errorMessage = null)
                }
            }

            try {
                val (categoriesResult, businessesResult) = coroutineScope {
                    val catDeferred = if (reset || _uiState.value.beautyCategories.isEmpty()) {
                        async { businessRepository.getCategories() }
                    } else {
                        null
                    }
                    val bizDeferred = async {
                        businessRepository.getBusinessesPage(
                            provinceName = provinceParam,
                            page = nextPage,
                            size = 20
                        )
                    }
                    catDeferred?.await() to bizDeferred.await()
                }

                val page = businessesResult.getOrElse { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isLoadingMore = false,
                            errorMessage = err.message ?: "Không thể tải danh sách cơ sở."
                        )
                    }
                    return@launch
                }

                val categories = categoriesResult?.getOrNull()
                val mergedBusinesses = if (reset) {
                    page.items
                } else {
                    (_uiState.value.allBusinesses + page.items).distinctBy { it.id }
                }

                val popular = mergedBusinesses.filter { !it.isDemo }.ifEmpty { mergedBusinesses }

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = null,
                        beautyCategories = categories?.filter { it.domainType == DomainType.BEAUTY_WELLNESS }
                            ?: state.beautyCategories,
                        diningCategories = categories?.filter { it.domainType == DomainType.FOOD_DRINK }
                            ?: state.diningCategories,
                        allBusinesses = mergedBusinesses,
                        popularBusinesses = popular,
                        recommendedBusinesses = mergedBusinesses,
                        totalBusinesses = page.total,
                        currentPage = page.page,
                        hasMore = page.hasMore
                    )
                }
            } catch (err: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = err.message ?: "Không thể kết nối máy chủ."
                    )
                }
            }
        }
    }

    fun toggleFavorite(businessId: String) {
        val userId = _uiState.value.user?.id ?: return
        viewModelScope.launch {
            favoriteRepository.toggleFavorite(userId, businessId)
                .onFailure { err ->
                    _uiState.update { it.copy(actionMessage = err.message ?: "Không thể cập nhật yêu thích.") }
                }
        }
    }

    fun clearActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    fun markNotificationsRead() {
        viewModelScope.launch {
            settingsRepository.markAllNotificationsRead()
        }
    }
}
