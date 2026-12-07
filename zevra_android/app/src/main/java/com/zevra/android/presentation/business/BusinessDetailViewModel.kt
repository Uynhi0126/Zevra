package com.zevra.android.presentation.business

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zevra.android.domain.model.Business
import com.zevra.android.domain.model.Review
import com.zevra.android.domain.model.Service
import com.zevra.android.domain.repository.AuthRepository
import com.zevra.android.domain.repository.BusinessRepository
import com.zevra.android.domain.repository.CityRepository
import com.zevra.android.domain.repository.FavoriteRepository
import com.zevra.android.domain.repository.ReviewRepository
import com.zevra.android.domain.usecase.CalculateBeautyBookingSummaryUseCase
import com.zevra.android.domain.usecase.CalculateDistanceKmUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BusinessDetailUiState(
    val isLoading: Boolean = true,
    val business: Business? = null,
    val businessCityName: String = "",
    val reviews: List<Review> = emptyList(),
    val isFavorite: Boolean = false,
    val distanceKm: Double? = null,
    val selectedServiceIds: Set<String> = emptySet(),
    val totalPriceVnd: Long = 0L,
    val totalDurationMinutes: Int = 0,
    val errorMessage: String? = null,
    val actionMessage: String? = null
)

@HiltViewModel
class BusinessDetailViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val businessRepository: BusinessRepository,
    private val cityRepository: CityRepository,
    private val favoriteRepository: FavoriteRepository,
    private val reviewRepository: ReviewRepository,
    private val calculateSummaryUseCase: CalculateBeautyBookingSummaryUseCase,
    private val calculateDistanceKmUseCase: CalculateDistanceKmUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(BusinessDetailUiState())
    val uiState: StateFlow<BusinessDetailUiState> = _uiState.asStateFlow()

    private var lastBusinessId: String = ""
    private var lastPreselectedIds: List<String> = emptyList()

    fun loadBusiness(businessId: String, preselectedServiceIds: List<String> = emptyList()) {
        lastBusinessId = businessId
        lastPreselectedIds = preselectedServiceIds
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val businessResult = businessRepository.getBusinessDetail(businessId)
            val business = businessResult.getOrElse { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        business = null,
                        errorMessage = err.message ?: "Không thể tải thông tin cơ sở."
                    )
                }
                return@launch
            }

            val user = authRepository.currentUser.first()
            val (reviewsRes, favRes) = coroutineScope {
                val reviewsDef = async { reviewRepository.getBusinessReviews(businessId, page = 0, size = 50) }
                val favDef = if (user != null) {
                    async { favoriteRepository.isFavorite(businessId) }
                } else {
                    null
                }
                reviewsDef.await() to favDef?.await()
            }

            val cityName = business.provinceName.ifBlank {
                cityRepository.getCityById(business.cityId)?.name.orEmpty()
            }
            val activeServices = business.services.filter { it.isActive }
            val initialSelection = preselectedServiceIds
                .filter { id -> activeServices.any { it.id == id } }
                .toSet()
            val selectedServices = activeServices.filter { initialSelection.contains(it.id) }
            val summary = calculateSummaryUseCase(selectedServices)

            _uiState.update {
                it.copy(
                    isLoading = false,
                    business = business,
                    businessCityName = cityName,
                    reviews = reviewsRes.getOrNull()?.items.orEmpty(),
                    isFavorite = favRes?.getOrNull() ?: false,
                    distanceKm = null,
                    selectedServiceIds = initialSelection,
                    totalPriceVnd = summary.totalPriceVnd,
                    totalDurationMinutes = summary.totalDurationMinutes,
                    errorMessage = null
                )
            }
        }
    }

    fun retry() {
        if (lastBusinessId.isNotBlank()) {
            loadBusiness(lastBusinessId, lastPreselectedIds)
        }
    }

    fun toggleService(service: Service) {
        if (!service.isActive) return
        val business = _uiState.value.business ?: return
        val updatedIds = if (_uiState.value.selectedServiceIds.contains(service.id)) {
            _uiState.value.selectedServiceIds - service.id
        } else {
            _uiState.value.selectedServiceIds + service.id
        }
        val selectedServices = business.services.filter { it.isActive && updatedIds.contains(it.id) }
        val summary = calculateSummaryUseCase(selectedServices)
        _uiState.update {
            it.copy(
                selectedServiceIds = updatedIds,
                totalPriceVnd = summary.totalPriceVnd,
                totalDurationMinutes = summary.totalDurationMinutes
            )
        }
    }

    fun toggleFavorite() {
        val business = _uiState.value.business ?: return
        viewModelScope.launch {
            val user = authRepository.currentUser.first() ?: return@launch
            val currentlyFav = _uiState.value.isFavorite
            val result = if (currentlyFav) {
                favoriteRepository.removeFavorite(user.id, business.id)
            } else {
                favoriteRepository.addFavorite(business.id)
            }
            result.onSuccess { nowFav ->
                _uiState.update { it.copy(isFavorite = nowFav, actionMessage = null) }
            }.onFailure { err ->
                _uiState.update { it.copy(actionMessage = err.message ?: "Không thể cập nhật yêu thích.") }
            }
        }
    }
}
