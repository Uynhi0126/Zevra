package com.zevra.backend.booking

import com.zevra.backend.business.BusinessRow
import com.zevra.backend.business.BusinessService
import com.zevra.backend.common.Actor
import com.zevra.backend.common.CurrentActor
import com.zevra.backend.common.DomainException
import com.zevra.backend.common.PageResponse
import com.zevra.backend.common.TimePolicy
import com.zevra.backend.common.badRequest
import com.zevra.backend.common.clampPage
import com.zevra.backend.common.conflict
import com.zevra.backend.common.forbidden
import com.zevra.backend.common.notFound
import com.zevra.backend.user.model.UserRole
import jakarta.validation.Valid
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.support.GeneratedKeyHolder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.sql.ResultSet
import java.sql.Statement
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

data class BeautyBookingRequest(
    val businessId: Long = 0,
    val serviceIds: List<Long> = emptyList(),
    val staffId: Long = 0,
    @field:NotBlank val startAt: String = ""
)

data class FoodDrinkBookingRequest(
    val businessId: Long = 0,
    val diningAreaId: Long = 0,
    @field:Min(1) val partySize: Int = 0,
    @field:NotBlank val startAt: String = ""
)

data class CancelRequest(@field:Size(max = 500) val reason: String? = null)
data class ReassignRequest(val staffId: Long = 0, @field:Size(max = 500) val reason: String? = null)
data class AdminExceptionRequest(
    @field:NotBlank val action: String = "",
    @field:NotBlank @field:Size(max = 500) val reason: String = ""
)

data class BookingServiceSnapshot(
    val serviceId: Long, val serviceName: String,
    val priceVnd: Long, val durationMinutes: Int
)

data class BookingResponse(
    val id: Long, val customerId: Long, val businessId: Long, val businessName: String,
    val bookingType: String, val status: String, val startAt: String, val endAt: String,
    val durationMinutes: Int, val totalPriceVnd: Long?, val staffId: Long?,
    val staffName: String?, val diningAreaId: Long?, val diningTableId: Long?,
    val partySize: Int?, val services: List<BookingServiceSnapshot>,
    val createdAt: String, val updatedAt: String
)

data class BookingHistoryResponse(
    val id: Long, val bookingId: Long, val eventType: String,
    val actorUserId: Long, val actorRole: String,
    val oldStatus: String?, val newStatus: String?,
    val oldStaffId: Long?, val newStaffId: Long?,
    val reason: String?, val createdAt: String
)

data class AvailabilityResponse(
    val available: Boolean, val startAt: String, val endAt: String,
    val durationMinutes: Int, val totalPriceVnd: Long?, val reasonCode: String?
)

data class SlotResponse(val startAt: String, val endAt: String, val available: Boolean)

data class BookingRow(
    val id: Long, val customerId: Long, val businessId: Long, val businessName: String,
    val providerId: Long, val domain: String, val bookingType: String, val status: String,
    val startAt: String, val endAt: String, val durationMinutes: Int,
    val totalPriceVnd: Long?, val staffId: Long?, val staffName: String?,
    val diningAreaId: Long?, val diningTableId: Long?, val partySize: Int?,
    val createdAt: String, val updatedAt: String
)

@Service
class BookingService(
    private val jdbc: JdbcTemplate,
    private val businessService: BusinessService,
    private val clock: Clock
) {
    private val bookingLock = Any()

    private val select = """
        SELECT bk.*, b.name AS business_name, b.provider_id, c.domain,
               (SELECT u.full_name FROM staff_profiles sp JOIN users u ON u.id=sp.user_id
                 WHERE sp.id = bk.staff_id) AS staff_name
        FROM bookings bk
        JOIN businesses b ON b.id = bk.business_id
        JOIN categories c ON c.id = b.category_id
    """.trimIndent()

    fun map(rs: ResultSet) = BookingRow(
        id = rs.getLong("id"), customerId = rs.getLong("customer_id"),
        businessId = rs.getLong("business_id"), businessName = rs.getString("business_name"),
        providerId = rs.getLong("provider_id"), domain = rs.getString("domain"),
        bookingType = rs.getString("booking_type"), status = rs.getString("status"),
        startAt = rs.getString("start_at"), endAt = rs.getString("end_at"),
        durationMinutes = rs.getInt("duration_minutes"),
        totalPriceVnd = (rs.getObject("total_price_vnd") as? Number)?.toLong(),
        staffId = (rs.getObject("staff_id") as? Number)?.toLong(),
        staffName = rs.getString("staff_name"),
        diningAreaId = (rs.getObject("dining_area_id") as? Number)?.toLong(),
        diningTableId = (rs.getObject("dining_table_id") as? Number)?.toLong(),
        partySize = (rs.getObject("party_size") as? Number)?.toInt(),
        createdAt = rs.getString("created_at"), updatedAt = rs.getString("updated_at")
    )

    fun findById(id: Long): BookingRow? =
        jdbc.query("$select WHERE bk.id = ?", { rs, _ -> map(rs) }, id).firstOrNull()

    fun snapshots(bookingId: Long): List<BookingServiceSnapshot> =
        jdbc.query(
            """SELECT service_id, service_name_snapshot, price_vnd_snapshot, duration_minutes_snapshot
               FROM booking_services WHERE booking_id=? ORDER BY id""",
            { rs, _ ->
                BookingServiceSnapshot(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getInt(4))
            }, bookingId
        )

    fun toResponse(row: BookingRow) = BookingResponse(
        row.id, row.customerId, row.businessId, row.businessName, row.bookingType,
        row.status, row.startAt, row.endAt, row.durationMinutes, row.totalPriceVnd,
        row.staffId, row.staffName, row.diningAreaId, row.diningTableId, row.partySize,
        snapshots(row.id), row.createdAt, row.updatedAt
    )

    // ---------- shared validation ----------
    private fun validateStart(start: Instant) {
        val now = Instant.now(clock)
        if (start.isBefore(now)) {
            badRequest("INVALID_BOOKING_TIME", "Booking start time must not be in the past.")
        }
        if (start.isAfter(now.plus(Duration.ofDays(30)))) {
            badRequest("BOOKING_HORIZON_EXCEEDED", "Bookings can be made at most 30 days in advance.")
        }
        val local = start.atZone(TimePolicy.ZONE)
        if (local.minute != 0 && local.minute != 30 || local.second != 0) {
            badRequest("INVALID_BOOKING_TIME", "Booking start time must be on a 00 or 30 minute mark.")
        }
    }

    private fun requireBookableBusiness(businessId: Long, domain: String): BusinessRow {
        val business = businessService.requirePublic(businessId)
        if (business.domain != domain) {
            badRequest("DOMAIN_MISMATCH", "Business domain does not match the booking type.")
        }
        return business
    }

    private fun requireWithinBusinessHours(businessId: Long, start: Instant, end: Instant) {
        val day = TimePolicy.localDayOfWeek(start)
        val row = jdbc.query(
            "SELECT open_time, close_time FROM business_hours WHERE business_id=? AND day_of_week=?",
            { rs, _ -> rs.getString(1) to rs.getString(2) }, businessId, day
        ).firstOrNull() ?: conflict("BUSINESS_CLOSED", "Business is closed on the requested day.")
        val date = TimePolicy.localDate(start)
        val open = TimePolicy.instantAt(date, LocalTime.parse(row.first))
        val close = TimePolicy.instantAt(date, LocalTime.parse(row.second))
        if (start.isBefore(open) || end.isAfter(close)) {
            conflict("BUSINESS_CLOSED", "Booking must fit within business operating hours.")
        }
    }

    private data class ServiceRow(
        val id: Long, val name: String, val priceVnd: Long, val durationMinutes: Int
    )

    private fun loadBeautyServices(businessId: Long, serviceIds: List<Long>): List<ServiceRow> {
        if (serviceIds.isEmpty()) badRequest("VALIDATION_ERROR", "At least one service is required.")
        if (serviceIds.distinct().size != serviceIds.size) {
            badRequest("VALIDATION_ERROR", "serviceIds must not contain duplicates.")
        }
        if (serviceIds.size > 20) badRequest("VALIDATION_ERROR", "Too many services.")
        return serviceIds.map { serviceId ->
            jdbc.query(
                """SELECT id,name,price_vnd,duration_minutes,is_active FROM services
                   WHERE id=? AND business_id=?""",
                { rs, _ ->
                    ServiceRow(rs.getLong(1), rs.getString(2), rs.getLong(3), rs.getInt(4)) to
                        (rs.getInt(5) == 1)
                }, serviceId, businessId
            ).firstOrNull()?.let { (row, active) ->
                if (!active) conflict("RESOURCE_INACTIVE", "Service ${row.id} is inactive.")
                row
            } ?: badRequest("VALIDATION_ERROR", "Service $serviceId does not belong to this business.")
        }
    }

    private fun validateStaff(
        businessId: Long, staffId: Long, serviceIds: List<Long>,
        start: Instant, end: Instant, excludeBookingId: Long? = null
    ) {
        val staff = jdbc.query(
            """SELECT sp.is_active, u.status FROM staff_profiles sp
               JOIN users u ON u.id=sp.user_id
               WHERE sp.id=? AND sp.business_id=?""",
            { rs, _ -> (rs.getInt(1) == 1) to rs.getString(2) }, staffId, businessId
        ).firstOrNull() ?: badRequest("VALIDATION_ERROR", "Staff does not belong to this business.")
        if (!staff.first || staff.second != "ACTIVE") {
            conflict("RESOURCE_INACTIVE", "Staff is inactive.")
        }
        serviceIds.forEach { serviceId ->
            val qualified = jdbc.queryForObject(
                "SELECT COUNT(*) FROM staff_services WHERE staff_id=? AND service_id=?",
                Int::class.java, staffId, serviceId
            ) ?: 0
            if (qualified == 0) {
                conflict("STAFF_NOT_QUALIFIED", "Staff is not qualified for every selected service.")
            }
        }
        val day = TimePolicy.localDayOfWeek(start)
        val hours = jdbc.query(
            "SELECT start_time, end_time FROM staff_working_hours WHERE staff_id=? AND day_of_week=?",
            { rs, _ -> rs.getString(1) to rs.getString(2) }, staffId, day
        ).firstOrNull()
            ?: conflict("STAFF_UNAVAILABLE", "Staff does not work on the requested day.")
        val date = TimePolicy.localDate(start)
        val workStart = TimePolicy.instantAt(date, LocalTime.parse(hours.first))
        val workEnd = TimePolicy.instantAt(date, LocalTime.parse(hours.second))
        if (start.isBefore(workStart) || end.isAfter(workEnd)) {
            conflict("STAFF_UNAVAILABLE", "Booking must fit within staff working hours.")
        }
        val overlap = jdbc.queryForObject(
            """SELECT COUNT(*) FROM bookings
               WHERE staff_id=? AND status IN ('CONFIRMED','COMPLETED')
                 AND start_at < ? AND end_at > ?
                 AND (? IS NULL OR id <> ?)""",
            Int::class.java, staffId, TimePolicy.formatUtc(end), TimePolicy.formatUtc(start),
            excludeBookingId, excludeBookingId
        ) ?: 0
        if (overlap > 0) {
            conflict("STAFF_UNAVAILABLE", "Staff already has a booking in this time range.")
        }
    }

    private fun findTable(
        businessId: Long, areaId: Long, partySize: Int, start: Instant, end: Instant
    ): Long? {
        if (partySize > 100) badRequest("VALIDATION_ERROR", "partySize is too large.")
        val area = jdbc.query(
            "SELECT is_active FROM dining_areas WHERE id=? AND business_id=?",
            { rs, _ -> rs.getInt(1) == 1 }, areaId, businessId
        ).firstOrNull() ?: badRequest("VALIDATION_ERROR", "Dining area does not belong to this business.")
        if (!area) conflict("RESOURCE_INACTIVE", "Dining area is inactive.")
        return jdbc.query(
            """SELECT t.id FROM dining_tables t
               WHERE t.business_id=? AND t.dining_area_id=? AND t.is_active=1 AND t.capacity >= ?
                 AND NOT EXISTS (
                   SELECT 1 FROM bookings bk
                   WHERE bk.dining_table_id = t.id AND bk.status IN ('CONFIRMED','COMPLETED')
                     AND bk.start_at < ? AND bk.end_at > ?)
               ORDER BY t.capacity ASC, t.id ASC LIMIT 1""",
            { rs, _ -> rs.getLong(1) },
            businessId, areaId, partySize,
            TimePolicy.formatUtc(end), TimePolicy.formatUtc(start)
        ).firstOrNull()
    }

    // ---------- availability (advisory) ----------
    fun beautyAvailability(
        businessId: Long, staffId: Long, serviceIds: List<Long>, startAt: String
    ): AvailabilityResponse {
        val start = TimePolicy.parseInstant(startAt)
        val services = try {
            requireBookableBusiness(businessId, "BEAUTY")
            loadBeautyServices(businessId, serviceIds)
        } catch (e: DomainException) {
            return AvailabilityResponse(false, startAt, startAt, 0, null, e.code)
        }
        val duration = services.sumOf { it.durationMinutes }
        val end = start.plus(Duration.ofMinutes(duration.toLong()))
        val total = services.sumOf { it.priceVnd }
        return try {
            validateStart(start)
            requireWithinBusinessHours(businessId, start, end)
            validateStaff(businessId, staffId, serviceIds, start, end)
            AvailabilityResponse(
                true, TimePolicy.formatUtc(start), TimePolicy.formatUtc(end),
                duration, total, null
            )
        } catch (e: DomainException) {
            AvailabilityResponse(
                false, TimePolicy.formatUtc(start), TimePolicy.formatUtc(end),
                duration, total, e.code
            )
        }
    }

    fun foodDrinkAvailability(
        businessId: Long, areaId: Long, partySize: Int, startAt: String
    ): AvailabilityResponse {
        val start = TimePolicy.parseInstant(startAt)
        val end = start.plus(Duration.ofMinutes(90))
        return try {
            requireBookableBusiness(businessId, "FOOD_DRINK")
            validateStart(start)
            requireWithinBusinessHours(businessId, start, end)
            val table = findTable(businessId, areaId, partySize, start, end)
            AvailabilityResponse(
                table != null, TimePolicy.formatUtc(start), TimePolicy.formatUtc(end),
                90, null, if (table == null) "TABLE_UNAVAILABLE" else null
            )
        } catch (e: DomainException) {
            AvailabilityResponse(
                false, TimePolicy.formatUtc(start), TimePolicy.formatUtc(end),
                90, null, e.code
            )
        }
    }

    fun beautySlots(
        businessId: Long, staffId: Long, serviceIds: List<Long>, date: String
    ): List<SlotResponse> {
        val localDate = try {
            LocalDate.parse(date)
        } catch (e: Exception) {
            badRequest("VALIDATION_ERROR", "date must use YYYY-MM-DD format.")
        }
        val slots = mutableListOf<SlotResponse>()
        var time = LocalTime.of(0, 0)
        while (true) {
            val start = TimePolicy.instantAt(localDate, time)
            val availability = beautyAvailability(
                businessId, staffId, serviceIds, TimePolicy.formatUtc(start)
            )
            if (availability.durationMinutes > 0) {
                slots += SlotResponse(
                    availability.startAt, availability.endAt, availability.available
                )
            }
            if (time == LocalTime.of(23, 30)) break
            time = time.plusMinutes(30)
        }
        return slots
    }

    fun foodDrinkSlots(
        businessId: Long, areaId: Long, partySize: Int, date: String
    ): List<SlotResponse> {
        val localDate = try {
            LocalDate.parse(date)
        } catch (e: Exception) {
            badRequest("VALIDATION_ERROR", "date must use YYYY-MM-DD format.")
        }
        val slots = mutableListOf<SlotResponse>()
        var time = LocalTime.of(0, 0)
        while (true) {
            val start = TimePolicy.instantAt(localDate, time)
            val availability = foodDrinkAvailability(
                businessId, areaId, partySize, TimePolicy.formatUtc(start)
            )
            slots += SlotResponse(availability.startAt, availability.endAt, availability.available)
            if (time == LocalTime.of(23, 30)) break
            time = time.plusMinutes(30)
        }
        return slots
    }

    // ---------- creation ----------
    @Transactional
    fun createBeauty(customerId: Long, request: BeautyBookingRequest): BookingResponse {
        synchronized(bookingLock) {
            val start = TimePolicy.parseInstant(request.startAt)
            validateStart(start)
            requireBookableBusiness(request.businessId, "BEAUTY")
            val services = loadBeautyServices(request.businessId, request.serviceIds)
            val duration = services.sumOf { it.durationMinutes }
            val total = services.sumOf { it.priceVnd }
            val end = start.plus(Duration.ofMinutes(duration.toLong()))
            requireWithinBusinessHours(request.businessId, start, end)
            validateStaff(request.businessId, request.staffId, request.serviceIds, start, end)

            val kh = GeneratedKeyHolder()
            jdbc.update({ conn ->
                conn.prepareStatement(
                    """INSERT INTO bookings(customer_id,business_id,booking_type,status,start_at,end_at,
                       duration_minutes,total_price_vnd,staff_id)
                       VALUES (?,?, 'BEAUTY','CONFIRMED',?,?,?,?,?)""",
                    Statement.RETURN_GENERATED_KEYS
                ).apply {
                    setLong(1, customerId); setLong(2, request.businessId)
                    setString(3, TimePolicy.formatUtc(start)); setString(4, TimePolicy.formatUtc(end))
                    setInt(5, duration); setLong(6, total); setLong(7, request.staffId)
                }
            }, kh)
            val bookingId = kh.key!!.toLong()
            services.forEach { service ->
                jdbc.update(
                    """INSERT INTO booking_services(booking_id,service_id,business_id,
                       service_name_snapshot,price_vnd_snapshot,duration_minutes_snapshot)
                       VALUES (?,?,?,?,?,?)""",
                    bookingId, service.id, request.businessId,
                    service.name, service.priceVnd, service.durationMinutes
                )
            }
            insertHistory(
                bookingId, "STATUS_CHANGE", customerId, UserRole.CUSTOMER,
                null, "CONFIRMED", null, null, null
            )
            return toResponse(findById(bookingId)!!)
        }
    }

    @Transactional
    fun createFoodDrink(customerId: Long, request: FoodDrinkBookingRequest): BookingResponse {
        synchronized(bookingLock) {
            val start = TimePolicy.parseInstant(request.startAt)
            validateStart(start)
            requireBookableBusiness(request.businessId, "FOOD_DRINK")
            val end = start.plus(Duration.ofMinutes(90))
            requireWithinBusinessHours(request.businessId, start, end)
            val tableId = findTable(
                request.businessId, request.diningAreaId, request.partySize, start, end
            ) ?: conflict(
                "TABLE_UNAVAILABLE",
                "No suitable table is available in this time range."
            )

            val kh = GeneratedKeyHolder()
            jdbc.update({ conn ->
                conn.prepareStatement(
                    """INSERT INTO bookings(customer_id,business_id,booking_type,status,start_at,end_at,
                       duration_minutes,dining_area_id,dining_table_id,party_size)
                       VALUES (?,?, 'FOOD_DRINK','CONFIRMED',?,?,90,?,?,?)""",
                    Statement.RETURN_GENERATED_KEYS
                ).apply {
                    setLong(1, customerId); setLong(2, request.businessId)
                    setString(3, TimePolicy.formatUtc(start)); setString(4, TimePolicy.formatUtc(end))
                    setLong(5, request.diningAreaId); setLong(6, tableId)
                    setInt(7, request.partySize)
                }
            }, kh)
            val bookingId = kh.key!!.toLong()
            insertHistory(
                bookingId, "STATUS_CHANGE", customerId, UserRole.CUSTOMER,
                null, "CONFIRMED", null, null, null
            )
            return toResponse(findById(bookingId)!!)
        }
    }

    private fun insertHistory(
        bookingId: Long, eventType: String, actorId: Long, actorRole: UserRole,
        oldStatus: String?, newStatus: String?,
        oldStaffId: Long?, newStaffId: Long?, reason: String?
    ) {
        jdbc.update(
            """INSERT INTO booking_history(booking_id,event_type,actor_user_id,actor_role,
               old_status,new_status,old_staff_id,new_staff_id,reason)
               VALUES (?,?,?,?,?,?,?,?,?)""",
            bookingId, eventType, actorId, actorRole.name,
            oldStatus, newStatus, oldStaffId, newStaffId, reason
        )
    }

    // ---------- queries & authorization ----------
    private fun staffProfile(actor: Actor): Pair<Long, Long>? =
        jdbc.query(
            "SELECT id, business_id FROM staff_profiles WHERE user_id=?",
            { rs, _ -> rs.getLong(1) to rs.getLong(2) }, actor.id
        ).firstOrNull()

    fun canView(actor: Actor, row: BookingRow): Boolean = when (actor.role) {
        UserRole.CUSTOMER -> row.customerId == actor.id
        UserRole.PROVIDER -> row.providerId == actor.id
        UserRole.ADMIN -> true
        UserRole.STAFF -> {
            val profile = staffProfile(actor)
            when {
                profile == null -> false
                row.bookingType == "BEAUTY" -> row.staffId == profile.first
                else -> row.businessId == profile.second
            }
        }
    }

    fun requireViewable(actor: Actor, bookingId: Long): BookingRow {
        val row = findById(bookingId) ?: notFound("Booking")
        if (!canView(actor, row)) notFound("Booking")
        return row
    }

    fun list(
        actor: Actor, status: String?, businessId: Long?,
        limit: Int, offset: Int
    ): Pair<List<BookingRow>, Long> {
        var where = "WHERE 1=1"
        val args = mutableListOf<Any>()
        when (actor.role) {
            UserRole.CUSTOMER -> { where += " AND bk.customer_id = ?"; args += actor.id }
            UserRole.PROVIDER -> { where += " AND b.provider_id = ?"; args += actor.id }
            UserRole.ADMIN -> Unit
            UserRole.STAFF -> {
                val profile = staffProfile(actor)
                    ?: return emptyList<BookingRow>() to 0L
                where += " AND ((bk.booking_type='BEAUTY' AND bk.staff_id=?) OR " +
                    "(bk.booking_type='FOOD_DRINK' AND bk.business_id=?))"
                args += profile.first; args += profile.second
            }
        }
        if (status != null) { where += " AND bk.status = ?"; args += status }
        if (businessId != null) { where += " AND bk.business_id = ?"; args += businessId }
        val total = jdbc.queryForObject(
            "SELECT COUNT(*) FROM bookings bk JOIN businesses b ON b.id=bk.business_id $where",
            Long::class.java, *args.toTypedArray()
        ) ?: 0
        val rows = jdbc.query(
            "$select $where ORDER BY bk.start_at DESC, bk.id DESC LIMIT ? OFFSET ?",
            { rs, _ -> map(rs) }, *(args + listOf(limit, offset)).toTypedArray()
        )
        return rows to total
    }

    fun history(bookingId: Long): List<BookingHistoryResponse> =
        jdbc.query(
            """SELECT id,booking_id,event_type,actor_user_id,actor_role,old_status,new_status,
               old_staff_id,new_staff_id,reason,created_at
               FROM booking_history WHERE booking_id=? ORDER BY id""",
            { rs, _ ->
                BookingHistoryResponse(
                    rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getLong(4),
                    rs.getString(5), rs.getString(6), rs.getString(7),
                    (rs.getObject(8) as? Number)?.toLong(),
                    (rs.getObject(9) as? Number)?.toLong(),
                    rs.getString(10), rs.getString(11)
                )
            }, bookingId
        )

    // ---------- lifecycle ----------
    @Transactional
    fun complete(actor: Actor, bookingId: Long): BookingResponse {
        synchronized(bookingLock) {
            val row = requireViewable(actor, bookingId)
            val allowed = when (actor.role) {
                UserRole.STAFF, UserRole.PROVIDER, UserRole.ADMIN -> true
                UserRole.CUSTOMER -> false
            }
            if (!allowed) forbidden("Customers cannot mark bookings completed.")
            if (row.status != "CONFIRMED") {
                conflict("INVALID_STATE", "Only CONFIRMED bookings can be completed.")
            }
            if (Instant.now(clock).isBefore(Instant.parse(row.startAt))) {
                conflict("INVALID_STATE", "A booking cannot be completed before its start time.")
            }
            transition(row, "COMPLETED", actor, null, "STATUS_CHANGE")
            return toResponse(findById(bookingId)!!)
        }
    }

    @Transactional
    fun cancel(actor: Actor, bookingId: Long, reason: String?): BookingResponse {
        synchronized(bookingLock) {
            val row = requireViewable(actor, bookingId)
            if (actor.role == UserRole.STAFF) forbidden("Staff cannot cancel bookings.")
            if (row.status != "CONFIRMED") {
                conflict("INVALID_STATE", "Only CONFIRMED bookings can be cancelled.")
            }
            when (actor.role) {
                UserRole.CUSTOMER -> {
                    val deadline = Instant.parse(row.startAt).minus(Duration.ofHours(2))
                    if (Instant.now(clock).isAfter(deadline)) {
                        conflict(
                            "CANCELLATION_WINDOW",
                            "Customers must cancel at least 2 hours before the start time."
                        )
                    }
                }
                UserRole.PROVIDER, UserRole.ADMIN -> {
                    if (reason.isNullOrBlank()) {
                        badRequest("VALIDATION_ERROR", "A cancellation reason is required.")
                    }
                }
                UserRole.STAFF -> Unit
            }
            transition(row, "CANCELLED", actor, reason?.trim()?.ifBlank { null }, "STATUS_CHANGE")
            return toResponse(findById(bookingId)!!)
        }
    }

    private fun transition(
        row: BookingRow, newStatus: String, actor: Actor, reason: String?, eventType: String
    ) {
        jdbc.update(
            "UPDATE bookings SET status=?, updated_at=strftime('%Y-%m-%dT%H:%M:%SZ','now') WHERE id=? AND status=?",
            newStatus, row.id, row.status
        )
        insertHistory(
            row.id, eventType, actor.id, actor.role,
            row.status, newStatus, null, null, reason
        )
    }

    @Transactional
    fun reassignStaff(actor: Actor, bookingId: Long, request: ReassignRequest): BookingResponse {
        synchronized(bookingLock) {
            if (actor.role != UserRole.PROVIDER) forbidden()
            val row = requireViewable(actor, bookingId)
            if (row.bookingType != "BEAUTY") {
                badRequest("DOMAIN_MISMATCH", "Staff reassignment applies to Beauty bookings.")
            }
            if (row.status != "CONFIRMED") {
                conflict("INVALID_STATE", "Only CONFIRMED bookings can be reassigned.")
            }
            if (request.staffId == row.staffId) {
                badRequest("VALIDATION_ERROR", "Replacement staff must differ from current staff.")
            }
            val serviceIds = snapshots(bookingId).map { it.serviceId }
            validateStaff(
                row.businessId, request.staffId, serviceIds,
                Instant.parse(row.startAt), Instant.parse(row.endAt),
                excludeBookingId = bookingId
            )
            jdbc.update(
                "UPDATE bookings SET staff_id=?, updated_at=strftime('%Y-%m-%dT%H:%M:%SZ','now') WHERE id=?",
                request.staffId, bookingId
            )
            insertHistory(
                bookingId, "STAFF_REASSIGN", actor.id, actor.role,
                null, null, row.staffId, request.staffId,
                request.reason?.trim()?.ifBlank { null }
            )
            return toResponse(findById(bookingId)!!)
        }
    }

    @Transactional
    fun adminException(actor: Actor, bookingId: Long, request: AdminExceptionRequest): BookingResponse {
        synchronized(bookingLock) {
            if (actor.role != UserRole.ADMIN) forbidden()
            val row = findById(bookingId) ?: notFound("Booking")
            val target = when (request.action.uppercase()) {
                "CANCEL" -> "CANCELLED"
                "COMPLETE" -> "COMPLETED"
                else -> badRequest("VALIDATION_ERROR", "action must be CANCEL or COMPLETE.")
            }
            if (row.status != "CONFIRMED") {
                conflict("INVALID_STATE", "Admin exceptions apply only to CONFIRMED bookings.")
            }
            transition(row, target, actor, request.reason.trim(), "ADMIN_EXCEPTION")
            return toResponse(findById(bookingId)!!)
        }
    }
}

@RestController
@RequestMapping("/api/v1/availability")
class AvailabilityController(private val bookingService: BookingService) {
    @GetMapping("/beauty")
    fun beauty(
        @RequestParam businessId: Long,
        @RequestParam staffId: Long,
        @RequestParam serviceIds: String,
        @RequestParam startAt: String
    ): AvailabilityResponse = bookingService.beautyAvailability(
        businessId, staffId, parseIds(serviceIds), startAt
    )

    @GetMapping("/beauty/slots")
    fun beautySlots(
        @RequestParam businessId: Long,
        @RequestParam staffId: Long,
        @RequestParam serviceIds: String,
        @RequestParam date: String
    ): List<SlotResponse> = bookingService.beautySlots(
        businessId, staffId, parseIds(serviceIds), date
    )

    @GetMapping("/food-drink")
    fun foodDrink(
        @RequestParam businessId: Long,
        @RequestParam diningAreaId: Long,
        @RequestParam partySize: Int,
        @RequestParam startAt: String
    ): AvailabilityResponse = bookingService.foodDrinkAvailability(
        businessId, diningAreaId, partySize, startAt
    )

    @GetMapping("/food-drink/slots")
    fun foodDrinkSlots(
        @RequestParam businessId: Long,
        @RequestParam diningAreaId: Long,
        @RequestParam partySize: Int,
        @RequestParam date: String
    ): List<SlotResponse> = bookingService.foodDrinkSlots(
        businessId, diningAreaId, partySize, date
    )

    private fun parseIds(value: String): List<Long> =
        value.split(",").map { part ->
            part.trim().toLongOrNull()
                ?: badRequest("VALIDATION_ERROR", "serviceIds must be comma-separated ids.")
        }
}

@RestController
@RequestMapping("/api/v1/bookings")
class BookingController(
    private val actor: CurrentActor,
    private val bookingService: BookingService
) {
    @PostMapping("/beauty")
    fun createBeauty(
        @Valid @RequestBody request: BeautyBookingRequest
    ): ResponseEntity<BookingResponse> {
        val customer = actor.requireRole(UserRole.CUSTOMER)
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(bookingService.createBeauty(customer.id, request))
    }

    @PostMapping("/food-drink")
    fun createFoodDrink(
        @Valid @RequestBody request: FoodDrinkBookingRequest
    ): ResponseEntity<BookingResponse> {
        val customer = actor.requireRole(UserRole.CUSTOMER)
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(bookingService.createFoodDrink(customer.id, request))
    }

    @GetMapping
    fun list(
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) businessId: Long?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): PageResponse<BookingResponse> {
        val me = actor.require()
        val (p, s) = clampPage(page, size)
        val filter = status?.uppercase()?.also {
            if (it !in setOf("CONFIRMED", "COMPLETED", "CANCELLED")) {
                badRequest("VALIDATION_ERROR", "Unknown booking status.")
            }
        }
        val (rows, total) = bookingService.list(me, filter, businessId, s, p * s)
        return PageResponse(rows.map(bookingService::toResponse), p, s, total)
    }

    @GetMapping("/{id}")
    fun detail(@PathVariable id: Long): BookingResponse {
        val me = actor.require()
        return bookingService.toResponse(bookingService.requireViewable(me, id))
    }

    @GetMapping("/{id}/history")
    fun history(@PathVariable id: Long): List<BookingHistoryResponse> {
        val me = actor.require()
        bookingService.requireViewable(me, id)
        return bookingService.history(id)
    }

    @PostMapping("/{id}/complete")
    fun complete(@PathVariable id: Long): BookingResponse =
        bookingService.complete(actor.require(), id)

    @PostMapping("/{id}/cancel")
    fun cancel(
        @PathVariable id: Long,
        @RequestBody(required = false) request: CancelRequest?
    ): BookingResponse = bookingService.cancel(actor.require(), id, request?.reason)

    @PostMapping("/{id}/reassign-staff")
    fun reassign(
        @PathVariable id: Long, @RequestBody request: ReassignRequest
    ): BookingResponse = bookingService.reassignStaff(actor.require(), id, request)
}

@RestController
@RequestMapping("/api/v1/admin/bookings")
class AdminBookingController(
    private val actor: CurrentActor,
    private val bookingService: BookingService
) {
    @PostMapping("/{id}/exception")
    fun exception(
        @PathVariable id: Long, @Valid @RequestBody request: AdminExceptionRequest
    ): BookingResponse = bookingService.adminException(actor.require(), id, request)
}
