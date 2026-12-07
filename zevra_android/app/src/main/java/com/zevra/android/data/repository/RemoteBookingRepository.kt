package com.zevra.android.data.repository

import com.zevra.android.data.remote.ApiErrorMapper
import com.zevra.android.data.remote.BeautyBookingRequestDto
import com.zevra.android.data.remote.CancelBookingRequestDto
import com.zevra.android.data.remote.FoodDrinkBookingRequestDto
import com.zevra.android.data.remote.ZevraApiService
import com.zevra.android.data.remote.ZevraTime
import com.zevra.android.data.remote.toApiStatus
import com.zevra.android.data.remote.toDomain
import com.zevra.android.domain.model.AvailabilityCheck
import com.zevra.android.domain.model.Booking
import com.zevra.android.domain.model.BookingHistoryEvent
import com.zevra.android.domain.model.BookingStatus
import com.zevra.android.domain.model.Business
import com.zevra.android.domain.model.DiningArea
import com.zevra.android.domain.model.PagedResult
import com.zevra.android.domain.model.Service
import com.zevra.android.domain.model.Staff
import com.zevra.android.domain.model.TimeSlotAvailability
import com.zevra.android.domain.repository.BookingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.flow
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RemoteBookingRepository @Inject constructor(
    private val apiService: ZevraApiService,
    private val errorMapper: ApiErrorMapper
) : BookingRepository {

    private val _bookingUpdates = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    override val bookingUpdates: Flow<Unit> = _bookingUpdates.asSharedFlow()

    override fun observeBookingsForCurrentUser(): Flow<List<Booking>> = flow {
        emit(getMyBookings(page = 0, size = 50).getOrThrow().items)
    }

    override suspend fun getMyBookings(
        status: BookingStatus?,
        page: Int,
        size: Int
    ): Result<PagedResult<Booking>> {
        return try {
            val response = apiService.getBookings(
                status = status?.toApiStatus(),
                page = page,
                size = size
            )
            Result.success(
                PagedResult(
                    items = response.items.map { it.toDomain() },
                    page = response.page,
                    size = response.size,
                    total = response.total
                )
            )
        } catch (error: Exception) {
            Result.failure(errorMapper.map(error, "Không thể tải danh sách lịch hẹn. Vui lòng thử lại."))
        }
    }

    override suspend fun getBeautySlots(
        businessId: String,
        staffId: String,
        serviceIds: List<String>,
        date: LocalDate
    ): Result<List<TimeSlotAvailability>> {
        val bizId = businessId.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Mã cơ sở không hợp lệ."))
        val stfId = staffId.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Mã nhân viên không hợp lệ."))
        val svcIds = serviceIds.mapNotNull { it.toLongOrNull() }
        if (svcIds.isEmpty()) {
            return Result.failure(IllegalArgumentException("Vui lòng chọn ít nhất một dịch vụ."))
        }
        return try {
            val dtos = apiService.getBeautySlots(
                businessId = bizId,
                staffId = stfId,
                serviceIds = svcIds.joinToString(","),
                date = date.toString()
            )
            Result.success(dtos.map { it.toDomain() })
        } catch (error: Exception) {
            Result.failure(errorMapper.map(error, "Không thể tải khung giờ trống. Vui lòng thử lại."))
        }
    }

    override suspend fun checkBeautyAvailability(
        businessId: String,
        staffId: String,
        serviceIds: List<String>,
        startAtUtc: String
    ): Result<AvailabilityCheck> {
        val bizId = businessId.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Mã cơ sở không hợp lệ."))
        val stfId = staffId.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Mã nhân viên không hợp lệ."))
        val svcIds = serviceIds.mapNotNull { it.toLongOrNull() }
        if (svcIds.isEmpty()) {
            return Result.failure(IllegalArgumentException("Vui lòng chọn ít nhất một dịch vụ."))
        }
        return try {
            val dto = apiService.checkBeautyAvailability(
                businessId = bizId,
                staffId = stfId,
                serviceIds = svcIds.joinToString(","),
                startAt = startAtUtc
            )
            Result.success(dto.toDomain())
        } catch (error: Exception) {
            Result.failure(errorMapper.map(error, "Không thể kiểm tra khung giờ. Vui lòng thử lại."))
        }
    }

    override suspend fun getFoodDrinkSlots(
        businessId: String,
        diningAreaId: String,
        partySize: Int,
        date: LocalDate
    ): Result<List<TimeSlotAvailability>> {
        val bizId = businessId.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Mã cơ sở không hợp lệ."))
        val areaId = diningAreaId.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Mã khu vực không hợp lệ."))
        return try {
            val dtos = apiService.getFoodDrinkSlots(
                businessId = bizId,
                diningAreaId = areaId,
                partySize = partySize,
                date = date.toString()
            )
            Result.success(dtos.map { it.toDomain() })
        } catch (error: Exception) {
            Result.failure(errorMapper.map(error, "Không thể tải khung giờ đặt bàn. Vui lòng thử lại."))
        }
    }

    override suspend fun getBookingsForStaffOnDate(staffId: String, date: LocalDate): List<Booking> =
        emptyList()

    override suspend fun getDiningBookingsForAreaOnDate(
        businessId: String,
        diningAreaId: String,
        date: LocalDate
    ): List<Booking> = emptyList()

    override suspend fun getBookingById(bookingId: String): Result<Booking> {
        val numericId = bookingId.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Mã lịch hẹn không hợp lệ."))
        return try {
            val dto = apiService.getBookingDetail(numericId)
            Result.success(dto.toDomain())
        } catch (error: Exception) {
            Result.failure(errorMapper.map(error, "Không thể tải chi tiết lịch hẹn."))
        }
    }

    override suspend fun getBookingHistory(bookingId: String): Result<List<BookingHistoryEvent>> {
        val numericId = bookingId.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Mã lịch hẹn không hợp lệ."))
        return try {
            val dtos = apiService.getBookingHistory(numericId)
            Result.success(dtos.map { it.toDomain() })
        } catch (error: Exception) {
            Result.failure(errorMapper.map(error, "Không thể tải lịch sử lịch hẹn."))
        }
    }

    override suspend fun createBeautyBooking(
        business: Business,
        services: List<Service>,
        staff: Staff,
        date: LocalDate,
        startTime: LocalTime,
        specialRequests: String?,
        startAtUtc: String?
    ): Result<Booking> {
        val bizId = business.id.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Mã cơ sở không hợp lệ."))
        val stfId = staff.id.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Mã nhân viên không hợp lệ."))
        val svcIds = services.mapNotNull { it.id.toLongOrNull() }
        if (svcIds.isEmpty()) {
            return Result.failure(IllegalArgumentException("Vui lòng chọn ít nhất một dịch vụ."))
        }
        val startIso = startAtUtc ?: ZevraTime.toUtcIso(date, startTime)
        return try {
            val dto = apiService.createBeautyBooking(
                BeautyBookingRequestDto(
                    businessId = bizId,
                    serviceIds = svcIds,
                    staffId = stfId,
                    startAt = startIso
                )
            )
            _bookingUpdates.tryEmit(Unit)
            Result.success(dto.toDomain())
        } catch (error: Exception) {
            Result.failure(errorMapper.map(error, "Không thể đặt lịch. Vui lòng thử lại."))
        }
    }

    override suspend fun createDiningReservation(
        business: Business,
        guestCount: Int,
        diningArea: DiningArea,
        date: LocalDate,
        startTime: LocalTime,
        specialRequests: String?,
        startAtUtc: String?
    ): Result<Booking> {
        val bizId = business.id.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Mã cơ sở không hợp lệ."))
        val areaId = diningArea.id.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Mã khu vực không hợp lệ."))
        val startIso = startAtUtc ?: ZevraTime.toUtcIso(date, startTime)
        return try {
            val dto = apiService.createFoodDrinkBooking(
                FoodDrinkBookingRequestDto(
                    businessId = bizId,
                    diningAreaId = areaId,
                    partySize = guestCount,
                    startAt = startIso
                )
            )
            _bookingUpdates.tryEmit(Unit)
            Result.success(dto.toDomain())
        } catch (error: Exception) {
            Result.failure(errorMapper.map(error, "Không thể đặt bàn. Vui lòng thử lại."))
        }
    }

    override suspend fun cancelBooking(bookingId: String, reason: String?): Result<Booking> {
        val numericId = bookingId.toLongOrNull()
            ?: return Result.failure(IllegalArgumentException("Mã lịch hẹn không hợp lệ."))
        return try {
            val dto = apiService.cancelBooking(
                bookingId = numericId,
                body = CancelBookingRequestDto(reason = reason?.trim()?.takeIf { it.isNotBlank() })
            )
            _bookingUpdates.tryEmit(Unit)
            Result.success(dto.toDomain())
        } catch (error: Exception) {
            Result.failure(errorMapper.map(error, "Không thể hủy lịch hẹn. Vui lòng thử lại."))
        }
    }
}
