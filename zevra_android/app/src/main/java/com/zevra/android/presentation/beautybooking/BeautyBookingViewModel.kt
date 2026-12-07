package com.zevra.android.presentation.beautybooking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zevra.android.data.remote.ZevraTime
import com.zevra.android.domain.model.Business
import com.zevra.android.domain.model.Service
import com.zevra.android.domain.model.Staff
import com.zevra.android.domain.model.StaffTier
import com.zevra.android.domain.model.TimeSlotAvailability
import com.zevra.android.domain.repository.AuthRepository
import com.zevra.android.domain.repository.BookingRepository
import com.zevra.android.domain.repository.BusinessRepository
import com.zevra.android.domain.repository.CityRepository
import com.zevra.android.domain.usecase.CalculateBeautyBookingSummaryUseCase
import com.zevra.android.domain.usecase.GetAvailableTimeSlotsUseCase
import com.zevra.android.domain.usecase.GetQualifiedStaffUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

data class BeautyBookingUiState(
    val isLoading: Boolean = true,
    val isSlotsLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val business: Business? = null,
    val businessCityName: String = "",
    val selectedServices: List<Service> = emptyList(),
    val totalPriceVnd: Long = 0L,
    val totalDurationMinutes: Int = 0,
    val qualifiedStaff: List<Staff> = emptyList(),
    val tierFilter: StaffTier? = null,
    val selectedStaff: Staff? = null,
    val bookingDates: List<LocalDate> = emptyList(),
    val unavailableDates: Set<LocalDate> = emptySet(),
    val selectedDate: LocalDate = ZevraTime.today().plusDays(1),
    val timeSlots: List<TimeSlotAvailability> = emptyList(),
    val selectedTime: LocalTime? = null,
    val selectedStartAtUtc: String? = null,
    val specialRequests: String = "",
    val slotsErrorMessage: String? = null,
    val errorMessage: String? = null
) {
    val filteredStaff: List<Staff>
        get() = if (tierFilter == null) qualifiedStaff else qualifiedStaff.filter { it.tier == tierFilter }
}

@HiltViewModel
class BeautyBookingViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val businessRepository: BusinessRepository,
    private val cityRepository: CityRepository,
    private val bookingRepository: BookingRepository,
    private val calculateSummaryUseCase: CalculateBeautyBookingSummaryUseCase,
    private val getQualifiedStaffUseCase: GetQualifiedStaffUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(BeautyBookingUiState())
    val uiState: StateFlow<BeautyBookingUiState> = _uiState.asStateFlow()

    private var lastBusinessId: String = ""
    private var lastServiceIds: List<String> = emptyList()

    fun initialize(businessId: String, selectedServiceIds: List<String>) {
        lastBusinessId = businessId
        lastServiceIds = selectedServiceIds
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val business = businessRepository.getBusinessDetail(businessId).getOrElse { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        business = null,
                        errorMessage = err.message ?: "Không thể tải thông tin cơ sở."
                    )
                }
                return@launch
            }
            val cityName = business.provinceName.ifBlank {
                cityRepository.getCityById(business.cityId)?.name.orEmpty()
            }
            val selectedServices = business.services.filter { it.isActive && selectedServiceIds.contains(it.id) }
            val summary = calculateSummaryUseCase(selectedServices)
            val qualified = getQualifiedStaffUseCase(business.staff, selectedServices.map { it.id }.toSet())
            val today = ZevraTime.today()
            val dates = (0L..GetAvailableTimeSlotsUseCase.MAX_ADVANCE_BOOKING_DAYS).map {
                today.plusDays(it)
            }
            val closedDays = if (business.workingHours.isNotEmpty()) {
                val openDaySet = business.workingHours.filter { !it.isClosed }.map { it.dayOfWeek }.toSet()
                dates.filter { it.dayOfWeek !in openDaySet }.toSet()
            } else {
                emptySet()
            }
            val defaultDate = dates.firstOrNull { it !in closedDays && it != today }
                ?: dates.firstOrNull { it !in closedDays }
                ?: dates.first()

            _uiState.update {
                it.copy(
                    isLoading = false,
                    business = business,
                    businessCityName = cityName,
                    selectedServices = selectedServices,
                    totalPriceVnd = summary.totalPriceVnd,
                    totalDurationMinutes = summary.totalDurationMinutes,
                    qualifiedStaff = qualified,
                    selectedStaff = qualified.firstOrNull(),
                    bookingDates = dates,
                    unavailableDates = closedDays,
                    selectedDate = defaultDate,
                    errorMessage = null
                )
            }
        }
    }

    fun retryInitialize() {
        if (lastBusinessId.isNotBlank()) {
            initialize(lastBusinessId, lastServiceIds)
        }
    }

    fun selectTierFilter(tier: StaffTier?) {
        _uiState.update { it.copy(tierFilter = tier) }
    }

    fun selectStaff(staff: Staff) {
        _uiState.update {
            it.copy(
                selectedStaff = staff,
                selectedTime = null,
                selectedStartAtUtc = null,
                errorMessage = null
            )
        }
    }

    fun loadScheduleForSelectedStaff(staffId: String? = null) {
        val state = _uiState.value
        val business = state.business ?: return
        val staff = if (staffId != null) {
            business.staff.firstOrNull { it.id == staffId } ?: state.selectedStaff
        } else {
            state.selectedStaff
        } ?: return

        _uiState.update { it.copy(selectedStaff = staff) }
        fetchSlotsFromApi(business.id, staff.id, state.selectedServices.map { it.id }, state.selectedDate)
    }

    fun selectDate(date: LocalDate) {
        val state = _uiState.value
        val business = state.business ?: return
        val staff = state.selectedStaff ?: return
        _uiState.update {
            it.copy(
                selectedDate = date,
                selectedTime = null,
                selectedStartAtUtc = null,
                errorMessage = null
            )
        }
        fetchSlotsFromApi(business.id, staff.id, state.selectedServices.map { it.id }, date)
    }

    fun retrySlots() {
        val state = _uiState.value
        val business = state.business ?: return
        val staff = state.selectedStaff ?: return
        fetchSlotsFromApi(business.id, staff.id, state.selectedServices.map { it.id }, state.selectedDate)
    }

    private fun fetchSlotsFromApi(
        businessId: String,
        staffId: String,
        serviceIds: List<String>,
        date: LocalDate
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSlotsLoading = true, slotsErrorMessage = null) }
            bookingRepository.getBeautySlots(
                businessId = businessId,
                staffId = staffId,
                serviceIds = serviceIds,
                date = date
            ).onSuccess { allSlots ->
                val availableSlots = allSlots.filter { it.isAvailable }
                val firstSlot = availableSlots.firstOrNull()
                _uiState.update {
                    it.copy(
                        isSlotsLoading = false,
                        timeSlots = availableSlots,
                        selectedTime = firstSlot?.time,
                        selectedStartAtUtc = firstSlot?.startAtUtc,
                        slotsErrorMessage = null
                    )
                }
                if (firstSlot?.startAtUtc != null) {
                    verifyAvailabilitySummary(businessId, staffId, serviceIds, firstSlot.startAtUtc)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSlotsLoading = false,
                        timeSlots = emptyList(),
                        selectedTime = null,
                        selectedStartAtUtc = null,
                        slotsErrorMessage = err.message ?: "Không thể tải khung giờ trống."
                    )
                }
            }
        }
    }

    fun selectTime(time: LocalTime) {
        val state = _uiState.value
        val matchedSlot = state.timeSlots.firstOrNull { it.time == time }
        _uiState.update {
            it.copy(
                selectedTime = time,
                selectedStartAtUtc = matchedSlot?.startAtUtc,
                errorMessage = null
            )
        }
        val business = state.business ?: return
        val staff = state.selectedStaff ?: return
        val startAtUtc = matchedSlot?.startAtUtc ?: ZevraTime.toUtcIso(state.selectedDate, time)
        viewModelScope.launch {
            verifyAvailabilitySummary(
                businessId = business.id,
                staffId = staff.id,
                serviceIds = state.selectedServices.map { it.id },
                startAtUtc = startAtUtc
            )
        }
    }

    private suspend fun verifyAvailabilitySummary(
        businessId: String,
        staffId: String,
        serviceIds: List<String>,
        startAtUtc: String
    ) {
        bookingRepository.checkBeautyAvailability(
            businessId = businessId,
            staffId = staffId,
            serviceIds = serviceIds,
            startAtUtc = startAtUtc
        ).onSuccess { check ->
            _uiState.update { state ->
                state.copy(
                    totalDurationMinutes = if (check.durationMinutes > 0) check.durationMinutes else state.totalDurationMinutes,
                    totalPriceVnd = check.totalPriceVnd ?: state.totalPriceVnd
                )
            }
        }
    }

    fun onSpecialRequestsChange(value: String) {
        _uiState.update { it.copy(specialRequests = value) }
    }

    fun confirmBooking(onBookingCreated: (bookingId: String) -> Unit) {
        val state = _uiState.value
        if (state.isSubmitting) return
        val business = state.business
        val staff = state.selectedStaff
        val selectedTime = state.selectedTime
        if (business == null || staff == null || selectedTime == null || state.selectedServices.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Vui lòng chọn nhân viên, ngày và khung giờ phù hợp.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            bookingRepository.createBeautyBooking(
                business = business,
                services = state.selectedServices,
                staff = staff,
                date = state.selectedDate,
                startTime = selectedTime,
                specialRequests = state.specialRequests,
                startAtUtc = state.selectedStartAtUtc
            ).onSuccess { booking ->
                _uiState.update { it.copy(isSubmitting = false) }
                onBookingCreated(booking.id)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = err.message ?: "Không thể xác nhận đặt lịch. Vui lòng thử lại."
                    )
                }
                // Refresh time slots from backend in case of conflict
                fetchSlotsFromApi(business.id, staff.id, state.selectedServices.map { it.id }, state.selectedDate)
            }
        }
    }
}
