package com.zevra.android.domain.usecase

import com.zevra.android.domain.model.Booking
import com.zevra.android.domain.model.BookingStatus
import com.zevra.android.domain.model.Business
import com.zevra.android.domain.model.BusinessStatus
import com.zevra.android.domain.model.DiningArea
import com.zevra.android.domain.model.DomainType
import com.zevra.android.domain.model.Service
import com.zevra.android.domain.model.Staff
import com.zevra.android.domain.model.TimeSlotAvailability
import com.zevra.android.utils.Formatters
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject

data class BeautyBookingSummary(
    val totalPriceVnd: Long,
    val totalDurationMinutes: Int
)

sealed interface CancellationEligibility {
    data object Eligible : CancellationEligibility
    data class Ineligible(val reason: String) : CancellationEligibility
}

class CalculateBeautyBookingSummaryUseCase @Inject constructor() {
    operator fun invoke(selectedServices: List<Service>): BeautyBookingSummary {
        return BeautyBookingSummary(
            totalPriceVnd = selectedServices.sumOf { it.priceVnd },
            totalDurationMinutes = selectedServices.sumOf { it.durationMinutes }
        )
    }
}

class GetQualifiedStaffUseCase @Inject constructor() {
    operator fun invoke(
        staffList: List<Staff>,
        selectedServiceIds: Set<String>
    ): List<Staff> {
        val activeStaff = staffList.filter { it.isAvailable }
        if (selectedServiceIds.isEmpty()) return activeStaff
        return activeStaff.filter { staff ->
            selectedServiceIds.all { serviceId ->
                staff.qualifiedServiceIds.contains(serviceId)
            }
        }
    }
}

class GetAvailableTimeSlotsUseCase @Inject constructor() {
    companion object {
        const val MAX_ADVANCE_BOOKING_DAYS = 30L
        const val DINING_DURATION_MINUTES = 90L
        // Non-normative UI candidate interval (15 vs 30 min step is an Open Decision in Spec v1.1 Appendix A)
        const val SLOT_STEP_MINUTES = 30L
    }

    operator fun invoke(
        business: Business,
        staff: Staff,
        date: LocalDate,
        totalDurationMinutes: Int,
        existingStaffBookings: List<Booking>,
        now: LocalDateTime = LocalDateTime.now()
    ): List<TimeSlotAvailability> {
        if (business.status != BusinessStatus.APPROVED || !business.isActive) return emptyList()
        if (business.domainType != DomainType.BEAUTY_WELLNESS) return emptyList()
        if (staff.businessId != business.id || !staff.isAvailable) return emptyList()
        if (totalDurationMinutes <= 0) return emptyList()

        val today = now.toLocalDate()
        if (date.isBefore(today) || date.isAfter(today.plusDays(MAX_ADVANCE_BOOKING_DAYS))) {
            return emptyList()
        }

        // BR-AVL-011 & BR-AVL-012: Max one working-hours window per weekday; same-day hours only
        // (overnight/midnight-spanning hours remain an Open Decision in Spec v1.1 Appendix A)
        val businessHours = business.workingHours.firstOrNull { it.dayOfWeek == date.dayOfWeek }
            ?: return emptyList()
        if (businessHours.isClosed || !businessHours.openTime.isBefore(businessHours.closeTime)) {
            return emptyList()
        }

        val staffHours = staff.workingHours.firstOrNull { it.dayOfWeek == date.dayOfWeek }
            ?: return emptyList()
        if (staffHours.isDayOff || !staffHours.startTime.isBefore(staffHours.endTime)) {
            return emptyList()
        }

        val bizOpenDateTime = LocalDateTime.of(date, businessHours.openTime)
        val bizCloseDateTime = LocalDateTime.of(date, businessHours.closeTime)
        val staffStartDateTime = LocalDateTime.of(date, staffHours.startTime)
        val staffEndDateTime = LocalDateTime.of(date, staffHours.endTime)

        val effectiveStartDateTime = if (bizOpenDateTime.isAfter(staffStartDateTime)) bizOpenDateTime else staffStartDateTime
        val effectiveEndDateTime = if (bizCloseDateTime.isBefore(staffEndDateTime)) bizCloseDateTime else staffEndDateTime
        if (!effectiveStartDateTime.isBefore(effectiveEndDateTime)) return emptyList()

        val duration = totalDurationMinutes.toLong()
        val activeBookings = existingStaffBookings.filter {
            it.status == BookingStatus.CONFIRMED && it.date == date
        }

        val slots = mutableListOf<TimeSlotAvailability>()
        var candidateStartDateTime = effectiveStartDateTime
        while (true) {
            val candidateEndDateTime = candidateStartDateTime.plusMinutes(duration)
            if (!candidateEndDateTime.isAfter(candidateStartDateTime)) break
            if (candidateEndDateTime.toLocalDate() != date) break
            if (candidateEndDateTime.isAfter(effectiveEndDateTime)) break

            val isPast = !candidateStartDateTime.isAfter(now)
            // BR-AVL-010 overlap check using LocalDateTime: existing_start < new_end AND existing_end > new_start
            val overlapsBooking = activeBookings.any { existing ->
                val existingStartDateTime = LocalDateTime.of(existing.date, existing.startTime)
                val existingEndDateTime = if (existing.endTime.isAfter(existing.startTime)) {
                    LocalDateTime.of(existing.date, existing.endTime)
                } else {
                    existingStartDateTime.plusMinutes(existing.totalDurationMinutes.toLong())
                }
                existingStartDateTime.isBefore(candidateEndDateTime) && existingEndDateTime.isAfter(candidateStartDateTime)
            }

            val reason = when {
                isPast -> "Time has passed"
                overlapsBooking -> "Staff already booked"
                else -> null
            }

            slots += TimeSlotAvailability(
                time = candidateStartDateTime.toLocalTime(),
                isAvailable = reason == null,
                unavailableReason = reason
            )

            val nextCandidateDateTime = candidateStartDateTime.plusMinutes(SLOT_STEP_MINUTES)
            if (nextCandidateDateTime.toLocalDate() != date || !nextCandidateDateTime.isAfter(candidateStartDateTime)) {
                break
            }
            candidateStartDateTime = nextCandidateDateTime
        }
        return slots
    }

    fun getDiningSlots(
        business: Business,
        diningArea: DiningArea,
        guestCount: Int,
        date: LocalDate,
        existingAreaBookings: List<Booking>,
        now: LocalDateTime = LocalDateTime.now()
    ): List<TimeSlotAvailability> {
        if (business.status != BusinessStatus.APPROVED || !business.isActive) return emptyList()
        if (business.domainType != DomainType.FOOD_DRINK) return emptyList()
        if (diningArea.businessId != business.id || !diningArea.isAvailable) return emptyList()
        if (guestCount < 1) return emptyList()

        val today = now.toLocalDate()
        if (date.isBefore(today) || date.isAfter(today.plusDays(MAX_ADVANCE_BOOKING_DAYS))) {
            return emptyList()
        }

        // BR-FD-005..010 & BR-BKG-009: Require active individual DiningTable records (no aggregate fallback)
        if (diningArea.tables.isEmpty()) return emptyList()
        val qualifyingTables = diningArea.tables.filter {
            it.isActive && it.capacity > 0 && it.capacity >= guestCount
        }
        if (qualifyingTables.isEmpty()) return emptyList()

        val businessHours = business.workingHours.firstOrNull { it.dayOfWeek == date.dayOfWeek }
            ?: return emptyList()
        if (businessHours.isClosed || !businessHours.openTime.isBefore(businessHours.closeTime)) {
            return emptyList()
        }

        val openDateTime = LocalDateTime.of(date, businessHours.openTime)
        val closeDateTime = LocalDateTime.of(date, businessHours.closeTime)

        val activeBookings = existingAreaBookings.filter {
            it.status == BookingStatus.CONFIRMED &&
                it.date == date &&
                it.diningAreaId == diningArea.id
        }

        val slots = mutableListOf<TimeSlotAvailability>()
        var candidateStartDateTime = openDateTime
        while (true) {
            val candidateEndDateTime = candidateStartDateTime.plusMinutes(DINING_DURATION_MINUTES)
            if (!candidateEndDateTime.isAfter(candidateStartDateTime)) break
            if (candidateEndDateTime.toLocalDate() != date) break
            if (candidateEndDateTime.isAfter(closeDateTime)) break

            val isPast = !candidateStartDateTime.isAfter(now)
            val overlappingBookings = activeBookings.filter { existing ->
                val existingStartDateTime = LocalDateTime.of(existing.date, existing.startTime)
                val existingEndDateTime = if (existing.endTime.isAfter(existing.startTime)) {
                    LocalDateTime.of(existing.date, existing.endTime)
                } else {
                    existingStartDateTime.plusMinutes(existing.totalDurationMinutes.toLong())
                }
                existingStartDateTime.isBefore(candidateEndDateTime) && existingEndDateTime.isAfter(candidateStartDateTime)
            }

            val occupiedTableIds = overlappingBookings.mapNotNull { it.diningTableId }.toSet()
            val unassignedOverlapCount = overlappingBookings.count { it.diningTableId == null }
            val freeQualifyingCount = qualifyingTables.count { !occupiedTableIds.contains(it.id) } - unassignedOverlapCount
            val isAreaFull = freeQualifyingCount <= 0

            val reason = when {
                isPast -> "Time has passed"
                isAreaFull -> "No suitable table available"
                else -> null
            }

            slots += TimeSlotAvailability(
                time = candidateStartDateTime.toLocalTime(),
                isAvailable = reason == null,
                unavailableReason = reason
            )

            val nextCandidateDateTime = candidateStartDateTime.plusMinutes(SLOT_STEP_MINUTES)
            if (nextCandidateDateTime.toLocalDate() != date || !nextCandidateDateTime.isAfter(candidateStartDateTime)) {
                break
            }
            candidateStartDateTime = nextCandidateDateTime
        }
        return slots
    }
}

class CheckBookingCancellationUseCase @Inject constructor() {
    companion object {
        const val CUTOFF_MINUTES = 120L
    }

    operator fun invoke(
        booking: Booking,
        now: LocalDateTime = LocalDateTime.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"))
    ): CancellationEligibility {
        if (booking.status != BookingStatus.CONFIRMED) {
            return CancellationEligibility.Ineligible(
                "Chỉ có thể hủy lịch hẹn ở trạng thái đã xác nhận."
            )
        }
        val bookingStart = LocalDateTime.of(booking.date, booking.startTime)
        val minutesUntilStart = Duration.between(now, bookingStart).toMinutes()
        return if (minutesUntilStart >= CUTOFF_MINUTES) {
            CancellationEligibility.Eligible
        } else {
            CancellationEligibility.Ineligible(
                "Tính năng hủy lịch hẹn bị khóa trong vòng 2 tiếng trước giờ hẹn. Vui lòng liên hệ trực tiếp cơ sở kinh doanh nếu bạn cần hỗ trợ khẩn cấp."
            )
        }
    }
}

class CalculateDistanceKmUseCase @Inject constructor() {
    operator fun invoke(
        userLat: Double?,
        userLng: Double?,
        businessLat: Double,
        businessLng: Double
    ): Double? {
        if (userLat == null || userLng == null) return null
        return Formatters.haversineKm(userLat, userLng, businessLat, businessLng)
    }
}
