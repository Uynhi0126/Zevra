package com.zevra.backend.business

import com.zevra.backend.common.CurrentActor
import com.zevra.backend.common.PageResponse
import com.zevra.backend.common.TimePolicy
import com.zevra.backend.common.badRequest
import com.zevra.backend.common.clampPage
import com.zevra.backend.common.conflict
import com.zevra.backend.common.forbidden
import com.zevra.backend.common.notFound
import com.zevra.backend.common.requireValidImageUrl
import com.zevra.backend.user.model.UserRole
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.support.GeneratedKeyHolder
import org.springframework.stereotype.Repository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.sql.ResultSet
import java.sql.Statement

data class CategoryResponse(val id: Long, val domain: String, val name: String)

data class BusinessRow(
    val id: Long, val providerId: Long, val categoryId: Long, val domain: String,
    val categoryName: String, val name: String, val description: String?,
    val phoneNumber: String?, val provinceName: String?, val wardName: String?,
    val addressDetail: String?, val latitude: Double?, val longitude: Double?,
    val avatarUrl: String?, val status: String, val isActive: Boolean,
    val ratingAvg: Double, val ratingCount: Long,
    val createdAt: String, val updatedAt: String
)

data class BusinessResponse(
    val id: Long, val providerId: Long, val categoryId: Long, val domain: String,
    val categoryName: String, val name: String, val description: String?,
    val phoneNumber: String?, val provinceName: String?, val wardName: String?,
    val addressDetail: String?, val latitude: Double?, val longitude: Double?,
    val avatarUrl: String?, val status: String, val isActive: Boolean,
    val ratingAvg: Double, val ratingCount: Long
) {
    companion object {
        fun from(b: BusinessRow) = BusinessResponse(
            b.id, b.providerId, b.categoryId, b.domain, b.categoryName, b.name,
            b.description, b.phoneNumber, b.provinceName, b.wardName, b.addressDetail,
            b.latitude, b.longitude, b.avatarUrl, b.status, b.isActive,
            b.ratingAvg, b.ratingCount
        )
    }
}

data class BusinessRequest(
    @field:NotBlank @field:Size(max = 200) val name: String = "",
    val categoryId: Long = 0,
    @field:Size(max = 2000) val description: String? = null,
    @field:Size(max = 32) val phoneNumber: String? = null,
    @field:Size(max = 120) val provinceName: String? = null,
    @field:Size(max = 120) val wardName: String? = null,
    @field:Size(max = 500) val addressDetail: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    @field:Size(max = 2048) val avatarUrl: String? = null
)

data class ImageRequest(
    @field:NotBlank @field:Size(max = 2048) val imageUrl: String = "",
    val sortOrder: Int = 0
)

data class ImageResponse(val id: Long, val businessId: Long, val imageUrl: String, val sortOrder: Int)

data class HourEntry(val dayOfWeek: Int = 0, val openTime: String = "", val closeTime: String = "")
data class HoursRequest(val hours: List<HourEntry> = emptyList())
data class ActiveRequest(val isActive: Boolean = true)
data class RejectRequest(@field:Size(max = 500) val reason: String? = null)

@Repository
class BusinessRepository(private val jdbc: JdbcTemplate) {
    private val select = """
        SELECT b.*, c.domain AS cat_domain, c.name AS cat_name
        FROM businesses b JOIN categories c ON c.id = b.category_id
    """.trimIndent()

    fun map(rs: ResultSet) = BusinessRow(
        id = rs.getLong("id"), providerId = rs.getLong("provider_id"),
        categoryId = rs.getLong("category_id"), domain = rs.getString("cat_domain"),
        categoryName = rs.getString("cat_name"), name = rs.getString("name"),
        description = rs.getString("description"), phoneNumber = rs.getString("phone_number"),
        provinceName = rs.getString("province_name"), wardName = rs.getString("ward_name"),
        addressDetail = rs.getString("address_detail"),
        latitude = rs.getObject("latitude") as? Double,
        longitude = rs.getObject("longitude") as? Double,
        avatarUrl = rs.getString("avatar_url"), status = rs.getString("status"),
        isActive = rs.getInt("is_active") == 1,
        ratingAvg = rs.getDouble("rating_avg"), ratingCount = rs.getLong("rating_count"),
        createdAt = rs.getString("created_at"), updatedAt = rs.getString("updated_at")
    )

    fun findById(id: Long): BusinessRow? =
        jdbc.query("$select WHERE b.id = ?", { rs, _ -> map(rs) }, id).firstOrNull()

    fun categories(domain: String?): List<CategoryResponse> {
        val sql = if (domain == null) {
            "SELECT id, domain, name FROM categories ORDER BY domain, id"
        } else {
            "SELECT id, domain, name FROM categories WHERE domain = ? ORDER BY id"
        }
        val args: Array<Any> = if (domain == null) emptyArray() else arrayOf(domain)
        return jdbc.query(sql, { rs, _ ->
            CategoryResponse(rs.getLong(1), rs.getString(2), rs.getString(3))
        }, *args)
    }

    fun categoryDomain(categoryId: Long): String? =
        jdbc.query("SELECT domain FROM categories WHERE id = ?", { rs, _ -> rs.getString(1) }, categoryId)
            .firstOrNull()

    fun insert(providerId: Long, r: BusinessRequest): Long {
        val kh = GeneratedKeyHolder()
        jdbc.update({ conn ->
            conn.prepareStatement(
                """INSERT INTO businesses(provider_id, category_id, name, description, phone_number,
                   province_name, ward_name, address_detail, latitude, longitude, avatar_url, status)
                   VALUES (?,?,?,?,?,?,?,?,?,?,?,'DRAFT')""",
                Statement.RETURN_GENERATED_KEYS
            ).apply {
                setLong(1, providerId); setLong(2, r.categoryId); setString(3, r.name.trim())
                setString(4, r.description); setString(5, r.phoneNumber)
                setString(6, r.provinceName); setString(7, r.wardName)
                setString(8, r.addressDetail)
                if (r.latitude == null) setNull(9, java.sql.Types.REAL) else setDouble(9, r.latitude)
                if (r.longitude == null) setNull(10, java.sql.Types.REAL) else setDouble(10, r.longitude)
                setString(11, r.avatarUrl)
            }
        }, kh)
        return kh.key!!.toLong()
    }

    fun update(id: Long, r: BusinessRequest) {
        jdbc.update(
            """UPDATE businesses SET category_id=?, name=?, description=?, phone_number=?,
               province_name=?, ward_name=?, address_detail=?, latitude=?, longitude=?, avatar_url=?,
               updated_at=strftime('%Y-%m-%dT%H:%M:%SZ','now') WHERE id=?""",
            r.categoryId, r.name.trim(), r.description, r.phoneNumber, r.provinceName,
            r.wardName, r.addressDetail, r.latitude, r.longitude, r.avatarUrl, id
        )
    }

    fun setStatus(id: Long, status: String) {
        jdbc.update(
            "UPDATE businesses SET status=?, updated_at=strftime('%Y-%m-%dT%H:%M:%SZ','now') WHERE id=?",
            status, id
        )
    }

    fun setActive(id: Long, active: Boolean) {
        jdbc.update(
            "UPDATE businesses SET is_active=?, updated_at=strftime('%Y-%m-%dT%H:%M:%SZ','now') WHERE id=?",
            if (active) 1 else 0, id
        )
    }

    fun listPublic(categoryId: Long?, domain: String?, q: String?, province: String?,
                   limit: Int, offset: Int): List<BusinessRow> {
        val (where, args) = publicFilter(categoryId, domain, q, province)
        return jdbc.query(
            "$select WHERE b.status='APPROVED' AND b.is_active=1 $where ORDER BY b.rating_avg DESC, b.id LIMIT ? OFFSET ?",
            { rs, _ -> map(rs) }, *(args + listOf(limit, offset)).toTypedArray()
        )
    }

    fun countPublic(categoryId: Long?, domain: String?, q: String?, province: String?): Long {
        val (where, args) = publicFilter(categoryId, domain, q, province)
        return jdbc.queryForObject(
            "SELECT COUNT(*) FROM businesses b JOIN categories c ON c.id=b.category_id " +
                "WHERE b.status='APPROVED' AND b.is_active=1 $where",
            Long::class.java, *args.toTypedArray()
        ) ?: 0
    }

    private fun publicFilter(categoryId: Long?, domain: String?, q: String?, province: String?):
        Pair<String, List<Any>> {
        var where = ""
        val args = mutableListOf<Any>()
        if (categoryId != null) { where += " AND b.category_id = ?"; args += categoryId }
        if (domain != null) { where += " AND c.domain = ?"; args += domain }
        if (!q.isNullOrBlank()) { where += " AND b.name LIKE ? COLLATE NOCASE"; args += "%${q.trim()}%" }
        if (!province.isNullOrBlank()) { where += " AND b.province_name = ?"; args += province }
        return where to args
    }

    fun listByProvider(providerId: Long, limit: Int, offset: Int): List<BusinessRow> =
        jdbc.query(
            "$select WHERE b.provider_id = ? ORDER BY b.id DESC LIMIT ? OFFSET ?",
            { rs, _ -> map(rs) }, providerId, limit, offset
        )

    fun countByProvider(providerId: Long): Long =
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM businesses WHERE provider_id = ?", Long::class.java, providerId
        ) ?: 0

    fun listByStatus(status: String?, limit: Int, offset: Int): List<BusinessRow> {
        return if (status == null) {
            jdbc.query("$select ORDER BY b.id DESC LIMIT ? OFFSET ?", { rs, _ -> map(rs) }, limit, offset)
        } else {
            jdbc.query(
                "$select WHERE b.status = ? ORDER BY b.id DESC LIMIT ? OFFSET ?",
                { rs, _ -> map(rs) }, status, limit, offset
            )
        }
    }

    fun countByStatus(status: String?): Long =
        if (status == null) {
            jdbc.queryForObject("SELECT COUNT(*) FROM businesses", Long::class.java) ?: 0
        } else {
            jdbc.queryForObject(
                "SELECT COUNT(*) FROM businesses WHERE status = ?", Long::class.java, status
            ) ?: 0
        }
}

@Service
class BusinessService(
    private val repo: BusinessRepository,
    private val jdbc: JdbcTemplate
) {
    fun requireOwned(providerId: Long, businessId: Long): BusinessRow {
        val business = repo.findById(businessId) ?: notFound("Business")
        if (business.providerId != providerId) forbidden()
        return business
    }

    fun requirePublic(businessId: Long): BusinessRow {
        val business = repo.findById(businessId) ?: notFound("Business")
        if (business.status != "APPROVED" || !business.isActive) notFound("Business")
        return business
    }

    private fun validateRequest(r: BusinessRequest) {
        repo.categoryDomain(r.categoryId)
            ?: badRequest("VALIDATION_ERROR", "categoryId does not exist.")
        if ((r.latitude == null) != (r.longitude == null)) {
            badRequest("VALIDATION_ERROR", "latitude and longitude must be provided together.")
        }
        if (r.latitude != null && (r.latitude < -90 || r.latitude > 90)) {
            badRequest("VALIDATION_ERROR", "latitude is out of range.")
        }
        if (r.longitude != null && (r.longitude < -180 || r.longitude > 180)) {
            badRequest("VALIDATION_ERROR", "longitude is out of range.")
        }
        r.avatarUrl?.takeIf { it.isNotBlank() }?.let { requireValidImageUrl(it) }
    }

    @Transactional
    fun create(providerId: Long, r: BusinessRequest): BusinessRow {
        validateRequest(r)
        return repo.findById(repo.insert(providerId, r))!!
    }

    @Transactional
    fun update(providerId: Long, businessId: Long, r: BusinessRequest): BusinessRow {
        val existing = requireOwned(providerId, businessId)
        validateRequest(r)
        if (existing.status != "DRAFT" && listOf(
                r.description, r.phoneNumber, r.provinceName, r.wardName,
                r.addressDetail, r.avatarUrl
            ).any { it.isNullOrBlank() } || (existing.status != "DRAFT" && r.latitude == null)
        ) {
            badRequest(
                "VALIDATION_ERROR",
                "Submitted businesses must keep description, phone, address, coordinates and avatar."
            )
        }
        repo.update(businessId, r)
        return repo.findById(businessId)!!
    }

    @Transactional
    fun submit(providerId: Long, businessId: Long): BusinessRow {
        val business = requireOwned(providerId, businessId)
        if (business.status != "DRAFT" && business.status != "REJECTED") {
            conflict("INVALID_STATE", "Only DRAFT or REJECTED businesses can be submitted for approval.")
        }
        val missing = mutableListOf<String>()
        if (business.description.isNullOrBlank()) missing += "description"
        if (business.phoneNumber.isNullOrBlank()) missing += "phoneNumber"
        if (business.provinceName.isNullOrBlank()) missing += "provinceName"
        if (business.wardName.isNullOrBlank()) missing += "wardName"
        if (business.addressDetail.isNullOrBlank()) missing += "addressDetail"
        if (business.latitude == null || business.longitude == null) missing += "coordinates"
        if (business.avatarUrl.isNullOrBlank()) missing += "avatarUrl"
        val hours = jdbc.queryForObject(
            "SELECT COUNT(*) FROM business_hours WHERE business_id = ?", Int::class.java, businessId
        ) ?: 0
        if (hours == 0) missing += "businessHours"
        if (missing.isNotEmpty()) {
            badRequest("VALIDATION_ERROR", "Missing required information: ${missing.joinToString(", ")}.")
        }
        repo.setStatus(businessId, "PENDING_APPROVAL")
        return repo.findById(businessId)!!
    }

    @Transactional
    fun adminTransition(businessId: Long, action: String): BusinessRow {
        val business = repo.findById(businessId) ?: notFound("Business")
        val target = when (action) {
            "approve" -> {
                if (business.status != "PENDING_APPROVAL") {
                    conflict("INVALID_STATE", "Only PENDING_APPROVAL businesses can be approved.")
                }
                "APPROVED"
            }
            "reject" -> {
                if (business.status != "PENDING_APPROVAL") {
                    conflict("INVALID_STATE", "Only PENDING_APPROVAL businesses can be rejected.")
                }
                "REJECTED"
            }
            "suspend" -> {
                if (business.status != "APPROVED") {
                    conflict("INVALID_STATE", "Only APPROVED businesses can be suspended.")
                }
                "SUSPENDED"
            }
            "reinstate" -> {
                if (business.status != "SUSPENDED") {
                    conflict("INVALID_STATE", "Only SUSPENDED businesses can be reinstated.")
                }
                "APPROVED"
            }
            else -> badRequest("VALIDATION_ERROR", "Unknown action.")
        }
        repo.setStatus(businessId, target)
        return repo.findById(businessId)!!
    }

    fun images(businessId: Long): List<ImageResponse> =
        jdbc.query(
            "SELECT id, business_id, image_url, sort_order FROM business_images WHERE business_id=? ORDER BY sort_order, id",
            { rs, _ -> ImageResponse(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getInt(4)) },
            businessId
        )

    @Transactional
    fun addImage(providerId: Long, businessId: Long, r: ImageRequest): ImageResponse {
        requireOwned(providerId, businessId)
        requireValidImageUrl(r.imageUrl)
        val kh = GeneratedKeyHolder()
        jdbc.update({ conn ->
            conn.prepareStatement(
                "INSERT INTO business_images(business_id, image_url, sort_order) VALUES (?,?,?)",
                Statement.RETURN_GENERATED_KEYS
            ).apply {
                setLong(1, businessId); setString(2, r.imageUrl.trim()); setInt(3, r.sortOrder)
            }
        }, kh)
        return ImageResponse(kh.key!!.toLong(), businessId, r.imageUrl.trim(), r.sortOrder)
    }

    @Transactional
    fun deleteImage(providerId: Long, businessId: Long, imageId: Long) {
        requireOwned(providerId, businessId)
        val deleted = jdbc.update(
            "DELETE FROM business_images WHERE id=? AND business_id=?", imageId, businessId
        )
        if (deleted == 0) notFound("Image")
    }

    fun hours(businessId: Long): List<HourEntry> =
        jdbc.query(
            "SELECT day_of_week, open_time, close_time FROM business_hours WHERE business_id=? ORDER BY day_of_week",
            { rs, _ -> HourEntry(rs.getInt(1), rs.getString(2), rs.getString(3)) }, businessId
        )

    @Transactional
    fun replaceHours(providerId: Long, businessId: Long, request: HoursRequest): List<HourEntry> {
        requireOwned(providerId, businessId)
        validateHours(request.hours.map { Triple(it.dayOfWeek, it.openTime, it.closeTime) })
        jdbc.update("DELETE FROM business_hours WHERE business_id=?", businessId)
        request.hours.forEach {
            jdbc.update(
                "INSERT INTO business_hours(business_id, day_of_week, open_time, close_time) VALUES (?,?,?,?)",
                businessId, it.dayOfWeek, it.openTime, it.closeTime
            )
        }
        return hours(businessId)
    }
}

fun validateHours(entries: List<Triple<Int, String, String>>) {
    if (entries.size > 7) badRequest("VALIDATION_ERROR", "At most 7 weekday entries are allowed.")
    val days = entries.map { it.first }
    if (days.distinct().size != days.size) {
        badRequest("VALIDATION_ERROR", "Duplicate weekday entries are not allowed.")
    }
    entries.forEach { (day, open, close) ->
        if (day !in 1..7) badRequest("VALIDATION_ERROR", "dayOfWeek must be between 1 and 7.")
        val openTime = TimePolicy.parseTime(open)
        val closeTime = TimePolicy.parseTime(close)
        if (!openTime.isBefore(closeTime)) {
            badRequest("VALIDATION_ERROR", "Opening time must precede closing time; overnight intervals are not supported.")
        }
    }
}

@RestController
@RequestMapping("/api/v1/provider/businesses")
class ProviderBusinessController(
    private val actor: CurrentActor,
    private val service: BusinessService,
    private val repo: BusinessRepository
) {
    @PostMapping
    fun create(@Valid @RequestBody request: BusinessRequest): ResponseEntity<BusinessResponse> {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(BusinessResponse.from(service.create(provider.id, request)))
    }

    @GetMapping
    fun list(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): PageResponse<BusinessResponse> {
        val provider = actor.requireRole(UserRole.PROVIDER)
        val (p, s) = clampPage(page, size)
        return PageResponse(
            repo.listByProvider(provider.id, s, p * s).map(BusinessResponse::from),
            p, s, repo.countByProvider(provider.id)
        )
    }

    @GetMapping("/{id}")
    fun detail(@PathVariable id: Long): BusinessResponse {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return BusinessResponse.from(service.requireOwned(provider.id, id))
    }

    @PutMapping("/{id}")
    fun update(
        @PathVariable id: Long,
        @Valid @RequestBody request: BusinessRequest
    ): BusinessResponse {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return BusinessResponse.from(service.update(provider.id, id, request))
    }

    @PostMapping("/{id}/submit")
    fun submit(@PathVariable id: Long): BusinessResponse {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return BusinessResponse.from(service.submit(provider.id, id))
    }

    @PatchMapping("/{id}/active")
    fun setActive(@PathVariable id: Long, @RequestBody request: ActiveRequest): BusinessResponse {
        val provider = actor.requireRole(UserRole.PROVIDER)
        service.requireOwned(provider.id, id)
        repo.setActive(id, request.isActive)
        return BusinessResponse.from(repo.findById(id)!!)
    }

    @GetMapping("/{id}/images")
    fun images(@PathVariable id: Long): List<ImageResponse> {
        val provider = actor.requireRole(UserRole.PROVIDER)
        service.requireOwned(provider.id, id)
        return service.images(id)
    }

    @PostMapping("/{id}/images")
    fun addImage(
        @PathVariable id: Long,
        @Valid @RequestBody request: ImageRequest
    ): ResponseEntity<ImageResponse> {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(service.addImage(provider.id, id, request))
    }

    @DeleteMapping("/{id}/images/{imageId}")
    fun deleteImage(@PathVariable id: Long, @PathVariable imageId: Long): ResponseEntity<Void> {
        val provider = actor.requireRole(UserRole.PROVIDER)
        service.deleteImage(provider.id, id, imageId)
        return ResponseEntity.noContent().build()
    }

    @GetMapping("/{id}/hours")
    fun hours(@PathVariable id: Long): List<HourEntry> {
        val provider = actor.requireRole(UserRole.PROVIDER)
        service.requireOwned(provider.id, id)
        return service.hours(id)
    }

    @PutMapping("/{id}/hours")
    fun replaceHours(@PathVariable id: Long, @RequestBody request: HoursRequest): List<HourEntry> {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return service.replaceHours(provider.id, id, request)
    }
}

@RestController
@RequestMapping("/api/v1/admin/businesses")
class AdminBusinessController(
    private val actor: CurrentActor,
    private val service: BusinessService,
    private val repo: BusinessRepository
) {
    @GetMapping
    fun list(
        @RequestParam(required = false) status: String?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): PageResponse<BusinessResponse> {
        actor.requireRole(UserRole.ADMIN)
        val (p, s) = clampPage(page, size)
        val filter = status?.uppercase()
        return PageResponse(
            repo.listByStatus(filter, s, p * s).map(BusinessResponse::from),
            p, s, repo.countByStatus(filter)
        )
    }

    @GetMapping("/{id}")
    fun detail(@PathVariable id: Long): BusinessResponse {
        actor.requireRole(UserRole.ADMIN)
        return BusinessResponse.from(repo.findById(id) ?: notFound("Business"))
    }

    @PostMapping("/{id}/approve")
    fun approve(@PathVariable id: Long): BusinessResponse {
        actor.requireRole(UserRole.ADMIN)
        return BusinessResponse.from(service.adminTransition(id, "approve"))
    }

    @PostMapping("/{id}/reject")
    fun reject(@PathVariable id: Long, @RequestBody(required = false) request: RejectRequest?): BusinessResponse {
        actor.requireRole(UserRole.ADMIN)
        return BusinessResponse.from(service.adminTransition(id, "reject"))
    }

    @PostMapping("/{id}/suspend")
    fun suspend(@PathVariable id: Long): BusinessResponse {
        actor.requireRole(UserRole.ADMIN)
        return BusinessResponse.from(service.adminTransition(id, "suspend"))
    }

    @PostMapping("/{id}/reinstate")
    fun reinstate(@PathVariable id: Long): BusinessResponse {
        actor.requireRole(UserRole.ADMIN)
        return BusinessResponse.from(service.adminTransition(id, "reinstate"))
    }
}
