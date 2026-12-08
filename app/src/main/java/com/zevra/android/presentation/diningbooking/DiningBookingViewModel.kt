package com.zevra.android.presentation.diningbooking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zevra.android.data.remote.ZevraTime
import com.zevra.android.domain.model.Business
import com.zevra.android.domain.model.DiningArea
import com.zevra.android.domain.model.Review
import com.zevra.android.domain.model.TimeSlotAvailability
import com.zevra.android.domain.repository.AuthRepository
import com.zevra.android.domain.repository.BookingRepository
import com.zevra.android.domain.repository.BusinessRepository
import com.zevra.android.domain.repository.CityRepository
import com.zevra.android.domain.repository.FavoriteRepository
import com.zevra.android.domain.repository.ReviewRepository
import com.zevra.android.domain.usecase.GetAvailableTimeSlotsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

data class DiningBookingUiState(
    val isLoading: Boolean = true,
    val isSlotsLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val business: Business? = null,
    val businessCityName: String = "",
    val reviews: List<Review> = emptyList(),
    val isFavorite: Boolean = false,
    val distanceKm: Double? = null,
    val guestCount: Int = 2,
    val maxGuestsAllowed: Int = 20,
    val selectedArea: DiningArea? = null,
    val bookingDates: List<LocalDate> = emptyList(),
    val selectedDate: LocalDate = ZevraTime.today().plusDays(1),
    val timeSlots: List<TimeSlotAvailability> = emptyList(),
    val selectedTime: LocalTime? = null,
    val selectedStartAtUtc: String? = null,
    val specialRequests: String = "",
    val slotsErrorMessage: String? = null,
    val errorMessage: String? = null,
    val actionMessage: String? = null
)

@HiltViewModel
class DiningBookingViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val businessRepository: BusinessRepository,
    private val cityRepository: CityRepository,
    private val bookingRepository: BookingRepository,
    private val favoriteRepository: FavoriteRepository,
    private val reviewRepository: ReviewRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DiningBookingUiState())
    val uiState: StateFlow<DiningBookingUiState> = _uiState.asStateFlow()

    private var lastBusinessId: String = ""

    fun loadRestaurant(businessId: String) {
        lastBusinessId = businessId
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val business = businessRepository.getBusinessDetail(businessId).getOrElse { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        business = null,
                        errorMessage = err.message ?: "Không thể tải thông tin cơ sở ẩm thực."
                    )
                }
                return@launch
            }

            val user = authRepository.currentUser.first()
            val (reviewsRes, favRes) = coroutineScope {
                val revDef = async { reviewRepository.getBusinessReviews(businessId, page = 0, size = 50) }
                val favDef = if (user != null) async { favoriteRepository.isFavorite(businessId) } else null
                revDef.await() to favDef?.await()
            }

            val cityName = business.provinceName.ifBlank {
                cityRepository.getCityById(business.cityId)?.name.orEmpty()
            }
            val activeAreas = business.diningAreas.filter { it.isAvailable }
            val defaultArea = activeAreas.firstOrNull()
            val today = ZevraTime.today()
            val dates = (0L..GetAvailableTimeSlotsUseCase.MAX_ADVANCE_BOOKING_DAYS).map {
                today.plusDays(it)
            }
            val defaultDate = dates.getOrElse(1) { dates.first() }

            _uiState.update {
                it.copy(
                    isLoading = false,
                    business = business,
                    businessCityName = cityName,
                    reviews = reviewsRes.getOrNull()?.items.orEmpty(),
                    isFavorite = favRes?.getOrNull() ?: false,
                    distanceKm = null,
                    maxGuestsAllowed = 20,
                    selectedArea = defaultArea,
                    bookingDates = dates,
                    selectedDate = defaultDate,
                    errorMessage = null
                )
            }

            refreshTimeSlots()
        }
    }

    fun retry() {
        if (lastBusinessId.isNotBlank()) {
            loadRestaurant(lastBusinessId)
        }
    }

    fun updateGuestCount(count: Int) {
        if (count < 1) return
        _uiState.update {
            it.copy(
                guestCount = count,
                selectedTime = null,
                selectedStartAtUtc = null,
                errorMessage = null
            )
        }
        refreshTimeSlots()
    }

    fun selectDiningArea(area: DiningArea) {
        _uiState.update {
            it.copy(
                selectedArea = area,
                selectedTime = null,
                selectedStartAtUtc = null,
                errorMessage = null
            )
        }
        refreshTimeSlots()
    }

    fun selectDate(date: LocalDate) {
        _uiState.update {
            it.copy(
                selectedDate = date,
                selectedTime = null,
                selectedStartAtUtc = null,
                errorMessage = null
            )
        }
        refreshTimeSlots()
    }

    fun selectTime(time: LocalTime) {
        val matched = _uiState.value.timeSlots.firstOrNull { it.time == time }
        _uiState.update {
            it.copy(
                selectedTime = time,
                selectedStartAtUtc = matched?.startAtUtc,
                errorMessage = null
            )
        }
    }

    fun onSpecialRequestsChange(value: String) {
        _uiState.update { it.copy(specialRequests = value) }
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

    fun retrySlots() {
        refreshTimeSlots()
    }

    private fun refreshTimeSlots() {
        val state = _uiState.value
        val business = state.business ?: return
        val area = state.selectedArea ?: run {
            _uiState.update {
                it.copy(
                    isSlotsLoading = false,
                    timeSlots = emptyList(),
                    selectedTime = null,
                    selectedStartAtUtc = null
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSlotsLoading = true, slotsErrorMessage = null) }
            bookingRepository.getFoodDrinkSlots(
                businessId = business.id,
                diningAreaId = area.id,
                partySize = state.guestCount,
                date = state.selectedDate
            ).onSuccess { allSlots ->
                val availableSlots = allSlots.filter { it.isAvailable }
                val first = availableSlots.firstOrNull()
                _uiState.update {
                    it.copy(
                        isSlotsLoading = false,
                        timeSlots = availableSlots,
                        selectedTime = first?.time,
                        selectedStartAtUtc = first?.startAtUtc,
                        slotsErrorMessage = null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSlotsLoading = false,
                        timeSlots = emptyList(),
                        selectedTime = null,
                        selectedStartAtUtc = null,
                        slotsErrorMessage = err.message ?: "Không thể tải khung giờ đặt bàn."
                    )
                }
            }
        }
    }

    fun confirmReservation(onReservationCreated: (bookingId: String) -> Unit) {
        val state = _uiState.value
        if (state.isSubmitting) return
        val business = state.business
        val area = state.selectedArea
        val time = state.selectedTime
        if (business == null || area == null || time == null) {
            _uiState.update { it.copy(errorMessage = "Vui lòng chọn khu vực, ngày và khung giờ đặt bàn phù hợp.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            bookingRepository.createDiningReservation(
                business = business,
                guestCount = state.guestCount,
                diningArea = area,
                date = state.selectedDate,
                startTime = time,
                specialRequests = state.specialRequests,
                startAtUtc = state.selectedStartAtUtc
            ).onSuccess { booking ->
                _uiState.update { it.copy(isSubmitting = false) }
                onReservationCreated(booking.id)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = err.message ?: "Không thể hoàn tất đặt bàn. Vui lòng thử lại."
                    )
                }
                refreshTimeSlots()
            }
        }
    }
}
