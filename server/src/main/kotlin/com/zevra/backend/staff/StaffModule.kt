package com.zevra.backend.staff

import com.zevra.backend.booking.BookingService
import com.zevra.backend.booking.BookingServiceSnapshot
import com.zevra.backend.business.HourEntry
import com.zevra.backend.catalog.ServiceResponse
import com.zevra.backend.common.CurrentActor
import com.zevra.backend.common.PageResponse
import com.zevra.backend.common.TimePolicy
import com.zevra.backend.common.badRequest
import com.zevra.backend.common.clampPage
import com.zevra.backend.common.forbidden
import com.zevra.backend.common.notFound
import com.zevra.backend.user.model.UserRole
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.sql.ResultSet
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

data class StaffBusinessSummary(
    val id: Long,
    val name: String,
    val domain: String,
    val status: String,
    val isActive: Boolean,
    val provinceName: String?,
    val wardName: String?,
    val addressDetail: String?
)

data class StaffMeResponse(
    val staffId: Long,
    val userId: Long,
    val fullName: String,
    val email: String,
    val phoneNumber: String?,
    val avatarUrl: String?,
    val isActive: Boolean,
    val business: StaffBusinessSummary,
    val services: List<ServiceResponse>,
    val workingHours: List<HourEntry>,
    val todayBookingCount: Long,
    val upcomingBookingCount: Long
)

data class StaffBookingResponse(
    val id: Long,
    val customerId: Long,
    val customerName: String,
    val businessId: Long,
    val businessName: String,
    val bookingType: String,
    val status: String,
    val startAt: String,
    val endAt: String,
    val durationMinutes: Int,
    val totalPriceVnd: Long?,
    val staffId: Long?,
    val staffName: String?,
    val services: List<BookingServiceSnapshot>,
    val createdAt: String,
    val updatedAt: String
)

private data class ActiveStaffContext(
    val staffId: Long,
    val userId: Long,
    val businessId: Long,
    val fullName: String,
    val email: String,
    val phoneNumber: String?,
    val avatarUrl: String?,
    val isActive: Boolean
)

@Service
class StaffPortalService(
    private val jdbc: JdbcTemplate,
    private val bookingService: BookingService,
    private val clock: Clock
) {
    private fun requireActiveStaff(userId: Long): ActiveStaffContext {
        val ctx = jdbc.query(
            """SELECT sp.id, sp.user_id, sp.business_id, u.full_name, u.email,
                      u.phone_number, u.avatar_url, sp.is_active, u.status
               FROM staff_profiles sp
               JOIN users u ON u.id = sp.user_id
               WHERE sp.user_id = ?""",
            { rs, _ ->
                ActiveStaffContext(
                    staffId = rs.getLong(1),
                    userId = rs.getLong(2),
                    businessId = rs.getLong(3),
                    fullName = rs.getString(4),
                    email = rs.getString(5),
                    phoneNumber = rs.getString(6),
                    avatarUrl = rs.getString(7),
                    isActive = rs.getInt(8) == 1 && rs.getString(9) == "ACTIVE"
                )
            },
            userId
        ).firstOrNull() ?: forbidden("Staff profile not found for this account.")

        if (!ctx.isActive) {
            forbidden("Staff profile is inactive.")
        }
        return ctx
    }

    fun me(userId: Long): StaffMeResponse {
        val ctx = requireActiveStaff(userId)
        val business = jdbc.query(
            """SELECT b.id, b.name, c.domain, b.status, b.is_active,
                      b.province_name, b.ward_name, b.address_detail
               FROM businesses b
               JOIN categories c ON c.id = b.category_id
               WHERE b.id = ?""",
            { rs, _ ->
                StaffBusinessSummary(
                    id = rs.getLong(1),
                    name = rs.getString(2),
                    domain = rs.getString(3),
                    status = rs.getString(4),
                    isActive = rs.getInt(5) == 1,
                    provinceName = rs.getString(6),
                    wardName = rs.getString(7),
                    addressDetail = rs.getString(8)
                )
            },
            ctx.businessId
        ).firstOrNull() ?: notFound("Business")

        val services = jdbc.query(
            """SELECT s.id, s.business_id, s.name, s.description, s.price_vnd,
                      s.duration_minutes, s.image_url, s.is_active
               FROM staff_services ss
               JOIN services s ON s.id = ss.service_id
               WHERE ss.staff_id = ? AND s.is_active = 1
               ORDER BY s.id""",
            { rs, _ ->
                ServiceResponse(
                    id = rs.getLong(1),
                    businessId = rs.getLong(2),
                    name = rs.getString(3),
                    description = rs.getString(4),
                    priceVnd = rs.getLong(5),
                    durationMinutes = rs.getInt(6),
                    imageUrl = rs.getString(7),
                    isActive = rs.getInt(8) == 1
                )
            },
            ctx.staffId
        )

        val workingHours = jdbc.query(
            """SELECT day_of_week, start_time, end_time
               FROM staff_working_hours
               WHERE staff_id = ?
               ORDER BY day_of_week""",
            { rs, _ -> HourEntry(rs.getInt(1), rs.getString(2), rs.getString(3)) },
            ctx.staffId
        )

        val now = Instant.now(clock)
        val todayLocal = TimePolicy.localDate(now)
        val todayStartUtc = TimePolicy.formatUtc(TimePolicy.instantAt(todayLocal, LocalTime.MIN))
        val tomorrowStartUtc = TimePolicy.formatUtc(TimePolicy.instantAt(todayLocal.plusDays(1), LocalTime.MIN))
        val nowUtc = TimePolicy.formatUtc(now)

        val todayCount = jdbc.queryForObject(
            """SELECT COUNT(*) FROM bookings
               WHERE booking_type = 'BEAUTY' AND staff_id = ?
                 AND start_at >= ? AND start_at < ?""",
            Long::class.java,
            ctx.staffId, todayStartUtc, tomorrowStartUtc
        ) ?: 0L

        val upcomingCount = jdbc.queryForObject(
            """SELECT COUNT(*) FROM bookings
               WHERE booking_type = 'BEAUTY' AND staff_id = ?
                 AND status = 'CONFIRMED' AND end_at >= ?""",
            Long::class.java,
            ctx.staffId, nowUtc
        ) ?: 0L

        return StaffMeResponse(
            staffId = ctx.staffId,
            userId = ctx.userId,
            fullName = ctx.fullName,
            email = ctx.email,
            phoneNumber = ctx.phoneNumber,
            avatarUrl = ctx.avatarUrl,
            isActive = ctx.isActive,
            business = business,
            services = services,
            workingHours = workingHours,
            todayBookingCount = todayCount,
            upcomingBookingCount = upcomingCount
        )
    }

    private val bookingSelect = """
        SELECT bk.id, bk.customer_id, cu.full_name AS customer_name,
               bk.business_id, b.name AS business_name, bk.booking_type, bk.status,
               bk.start_at, bk.end_at, bk.duration_minutes, bk.total_price_vnd,
               bk.staff_id, su.full_name AS staff_name, bk.created_at, bk.updated_at
        FROM bookings bk
        JOIN businesses b ON b.id = bk.business_id
        JOIN users cu ON cu.id = bk.customer_id
        LEFT JOIN staff_profiles sp ON sp.id = bk.staff_id
        LEFT JOIN users su ON su.id = sp.user_id
    """.trimIndent()

    private fun mapBooking(rs: ResultSet): StaffBookingResponse {
        val bookingId = rs.getLong("id")
        return StaffBookingResponse(
            id = bookingId,
            customerId = rs.getLong("customer_id"),
            customerName = rs.getString("customer_name"),
            businessId = rs.getLong("business_id"),
            businessName = rs.getString("business_name"),
            bookingType = rs.getString("booking_type"),
            status = rs.getString("status"),
            startAt = rs.getString("start_at"),
            endAt = rs.getString("end_at"),
            durationMinutes = rs.getInt("duration_minutes"),
            totalPriceVnd = (rs.getObject("total_price_vnd") as? Number)?.toLong(),
            staffId = (rs.getObject("staff_id") as? Number)?.toLong(),
            staffName = rs.getString("staff_name"),
            services = emptyList(),
            createdAt = rs.getString("created_at"),
            updatedAt = rs.getString("updated_at")
        )
    }

    fun listBookings(
        userId: Long,
        scope: String?,
        date: String?,
        status: String?,
        page: Int,
        size: Int
    ): PageResponse<StaffBookingResponse> {
        val ctx = requireActiveStaff(userId)
        val (p, s) = clampPage(page, size)

        val where = StringBuilder("WHERE bk.booking_type = 'BEAUTY' AND bk.staff_id = ?")
        val args = mutableListOf<Any>(ctx.staffId)

        val normalizedStatus = status?.trim()?.takeIf { it.isNotEmpty() }?.uppercase()
        if (normalizedStatus != null) {
            if (normalizedStatus !in setOf("CONFIRMED", "COMPLETED", "CANCELLED")) {
                badRequest("VALIDATION_ERROR", "Unknown booking status.")
            }
            where.append(" AND bk.status = ?")
            args += normalizedStatus
        }

        val normalizedDate = date?.trim()?.takeIf { it.isNotEmpty() }
        if (normalizedDate != null) {
            val localDate = try {
                LocalDate.parse(normalizedDate)
            } catch (_: Exception) {
                badRequest("VALIDATION_ERROR", "date must use YYYY-MM-DD format.")
            }
            val startUtc = TimePolicy.formatUtc(TimePolicy.instantAt(localDate, LocalTime.MIN))
            val endUtc = TimePolicy.formatUtc(TimePolicy.instantAt(localDate.plusDays(1), LocalTime.MIN))
            where.append(" AND bk.start_at >= ? AND bk.start_at < ?")
            args += startUtc
            args += endUtc
        }

        val now = Instant.now(clock)
        val normalizedScope = scope?.trim()?.lowercase()?.ifEmpty { "all" } ?: "all"
        val orderBy = when (normalizedScope) {
            "today" -> {
                val todayLocal = TimePolicy.localDate(now)
                where.append(" AND bk.start_at >= ? AND bk.start_at < ?")
                args += TimePolicy.formatUtc(TimePolicy.instantAt(todayLocal, LocalTime.MIN))
                args += TimePolicy.formatUtc(TimePolicy.instantAt(todayLocal.plusDays(1), LocalTime.MIN))
                "ORDER BY bk.start_at ASC, bk.id ASC"
            }
            "upcoming" -> {
                where.append(" AND bk.status = 'CONFIRMED' AND bk.end_at >= ?")
                args += TimePolicy.formatUtc(now)
                "ORDER BY bk.start_at ASC, bk.id ASC"
            }
            "history" -> {
                where.append(" AND (bk.status IN ('COMPLETED', 'CANCELLED') OR bk.end_at < ?)")
                args += TimePolicy.formatUtc(now)
                "ORDER BY bk.start_at DESC, bk.id DESC"
            }
            "all" -> "ORDER BY bk.start_at DESC, bk.id DESC"
            else -> badRequest("VALIDATION_ERROR", "scope must be today, upcoming, history, or all.")
        }

        val total = jdbc.queryForObject(
            "SELECT COUNT(*) FROM bookings bk $where",
            Long::class.java,
            *args.toTypedArray()
        ) ?: 0L

        // Query bookings first, then load service snapshots outside row mapper
        // to avoid deadlocking the single-connection SQLite Hikari pool.
        val rows = jdbc.query(
            "$bookingSelect $where $orderBy LIMIT ? OFFSET ?",
            { rs, _ -> mapBooking(rs) },
            *(args + listOf(s, p * s)).toTypedArray()
        )
        val enriched = rows.map { it.copy(services = bookingService.snapshots(it.id)) }
        return PageResponse(enriched, p, s, total)
    }

    fun bookingDetail(userId: Long, bookingId: Long): StaffBookingResponse {
        val ctx = requireActiveStaff(userId)
        val row = jdbc.query(
            "$bookingSelect WHERE bk.id = ? AND bk.booking_type = 'BEAUTY' AND bk.staff_id = ?",
            { rs, _ -> mapBooking(rs) },
            bookingId, ctx.staffId
        ).firstOrNull() ?: notFound("Booking")
        return row.copy(services = bookingService.snapshots(row.id))
    }
}

@RestController
@RequestMapping("/api/v1/staff")
class StaffPortalController(
    private val actor: CurrentActor,
    private val service: StaffPortalService
) {
    @GetMapping("/me")
    fun me(): StaffMeResponse {
        val staff = actor.requireRole(UserRole.STAFF)
        return service.me(staff.id)
    }

    @GetMapping("/bookings")
    fun listBookings(
        @RequestParam(required = false) scope: String?,
        @RequestParam(required = false) date: String?,
        @RequestParam(required = false) status: String?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): PageResponse<StaffBookingResponse> {
        val staff = actor.requireRole(UserRole.STAFF)
        return service.listBookings(staff.id, scope, date, status, page, size)
    }

    @GetMapping("/bookings/{id}")
    fun bookingDetail(@PathVariable id: Long): StaffBookingResponse {
        val staff = actor.requireRole(UserRole.STAFF)
        return service.bookingDetail(staff.id, id)
    }
}
