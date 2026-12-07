package com.zevra.backend.catalog

import com.zevra.backend.account.AccountService
import com.zevra.backend.account.ProvisionAccountRequest
import com.zevra.backend.business.ActiveRequest
import com.zevra.backend.business.BusinessService
import com.zevra.backend.business.HourEntry
import com.zevra.backend.business.ImageRequest
import com.zevra.backend.business.ImageResponse
import com.zevra.backend.business.validateHours
import com.zevra.backend.common.CurrentActor
import com.zevra.backend.common.badRequest
import com.zevra.backend.common.conflict
import com.zevra.backend.common.notFound
import com.zevra.backend.common.requireValidImageUrl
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
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.sql.Statement

data class ServiceRequest(
    @field:NotBlank @field:Size(max = 200) val name: String = "",
    @field:Size(max = 2000) val description: String? = null,
    @field:Min(1) val priceVnd: Long = 0,
    @field:Min(1) val durationMinutes: Int = 0,
    @field:Size(max = 2048) val imageUrl: String? = null
)

data class ServiceResponse(
    val id: Long, val businessId: Long, val name: String, val description: String?,
    val priceVnd: Long, val durationMinutes: Int, val imageUrl: String?, val isActive: Boolean
)

data class StaffResponse(
    val id: Long, val userId: Long, val businessId: Long, val fullName: String,
    val email: String, val phoneNumber: String?, val avatarUrl: String?,
    val accountStatus: String, val isActive: Boolean, val serviceIds: List<Long>
)

data class StaffServicesRequest(val serviceIds: List<Long> = emptyList())
data class StaffHoursRequest(val hours: List<HourEntry> = emptyList())

data class DiningAreaRequest(
    @field:NotBlank @field:Size(max = 120) val name: String = ""
)

data class DiningAreaResponse(
    val id: Long, val businessId: Long, val name: String, val isActive: Boolean
)

data class DiningTableRequest(
    @field:NotBlank @field:Size(max = 60) val code: String = "",
    val diningAreaId: Long = 0,
    @field:Min(1) val capacity: Int = 0
)

data class DiningTableResponse(
    val id: Long, val businessId: Long, val diningAreaId: Long,
    val code: String, val capacity: Int, val isActive: Boolean
)

@Service
class CatalogService(
    private val jdbc: JdbcTemplate,
    private val businessService: BusinessService
) {
    // ---------- Beauty services ----------
    fun services(businessId: Long, activeOnly: Boolean): List<ServiceResponse> {
        val sql = "SELECT id,business_id,name,description,price_vnd,duration_minutes,image_url,is_active " +
            "FROM services WHERE business_id=?" + (if (activeOnly) " AND is_active=1" else "") +
            " ORDER BY id"
        return jdbc.query(sql, { rs, _ ->
            ServiceResponse(
                rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                rs.getLong(5), rs.getInt(6), rs.getString(7), rs.getInt(8) == 1
            )
        }, businessId)
    }

    @Transactional
    fun createService(providerId: Long, businessId: Long, r: ServiceRequest): ServiceResponse {
        val business = businessService.requireOwned(providerId, businessId)
        if (business.domain != "BEAUTY") {
            badRequest("DOMAIN_MISMATCH", "Services can only be created for Beauty businesses.")
        }
        if (r.durationMinutes > 720) badRequest("VALIDATION_ERROR", "durationMinutes is too large.")
        r.imageUrl?.takeIf { it.isNotBlank() }?.let { requireValidImageUrl(it) }
        val kh = GeneratedKeyHolder()
        jdbc.update({ conn ->
            conn.prepareStatement(
                "INSERT INTO services(business_id,name,description,price_vnd,duration_minutes,image_url) VALUES (?,?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS
            ).apply {
                setLong(1, businessId); setString(2, r.name.trim()); setString(3, r.description)
                setLong(4, r.priceVnd); setInt(5, r.durationMinutes); setString(6, r.imageUrl)
            }
        }, kh)
        return services(businessId, false).first { it.id == kh.key!!.toLong() }
    }

    @Transactional
    fun updateService(
        providerId: Long, businessId: Long, serviceId: Long, r: ServiceRequest
    ): ServiceResponse {
        businessService.requireOwned(providerId, businessId)
        if (r.durationMinutes > 720) badRequest("VALIDATION_ERROR", "durationMinutes is too large.")
        r.imageUrl?.takeIf { it.isNotBlank() }?.let { requireValidImageUrl(it) }
        val updated = jdbc.update(
            """UPDATE services SET name=?,description=?,price_vnd=?,duration_minutes=?,image_url=?,
               updated_at=strftime('%Y-%m-%dT%H:%M:%SZ','now') WHERE id=? AND business_id=?""",
            r.name.trim(), r.description, r.priceVnd, r.durationMinutes, r.imageUrl,
            serviceId, businessId
        )
        if (updated == 0) notFound("Service")
        return services(businessId, false).first { it.id == serviceId }
    }

    @Transactional
    fun setServiceActive(providerId: Long, businessId: Long, serviceId: Long, active: Boolean): ServiceResponse {
        businessService.requireOwned(providerId, businessId)
        val updated = jdbc.update(
            "UPDATE services SET is_active=?, updated_at=strftime('%Y-%m-%dT%H:%M:%SZ','now') WHERE id=? AND business_id=?",
            if (active) 1 else 0, serviceId, businessId
        )
        if (updated == 0) notFound("Service")
        return services(businessId, false).first { it.id == serviceId }
    }

    // ---------- Staff ----------
    fun staffList(businessId: Long, activeOnly: Boolean): List<StaffResponse> {
        val sql = """
            SELECT sp.id, sp.user_id, sp.business_id, u.full_name, u.email, u.phone_number,
                   u.avatar_url, u.status, sp.is_active
            FROM staff_profiles sp JOIN users u ON u.id = sp.user_id
            WHERE sp.business_id = ? ${if (activeOnly) "AND sp.is_active=1 AND u.status='ACTIVE'" else ""}
            ORDER BY sp.id
        """.trimIndent()
        // Note: no nested queries inside the row mapper; the SQLite pool has
        // a single connection, so a nested query would deadlock waiting for it.
        val staff = jdbc.query(sql, { rs, _ ->
            StaffResponse(
                rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getString(4), rs.getString(5),
                rs.getString(6), rs.getString(7), rs.getString(8), rs.getInt(9) == 1,
                emptyList()
            )
        }, businessId)
        return staff.map { member ->
            member.copy(
                serviceIds = jdbc.query(
                    "SELECT service_id FROM staff_services WHERE staff_id=? ORDER BY service_id",
                    { r2, _ -> r2.getLong(1) }, member.id
                )
            )
        }
    }

    fun requireStaffInBusiness(businessId: Long, staffId: Long): StaffResponse =
        staffList(businessId, false).firstOrNull { it.id == staffId } ?: notFound("Staff")

    @Transactional
    fun setStaffActive(providerId: Long, businessId: Long, staffId: Long, active: Boolean): StaffResponse {
        businessService.requireOwned(providerId, businessId)
        val staff = requireStaffInBusiness(businessId, staffId)
        jdbc.update(
            "UPDATE staff_profiles SET is_active=?, updated_at=strftime('%Y-%m-%dT%H:%M:%SZ','now') WHERE id=?",
            if (active) 1 else 0, staffId
        )
        // Deactivating a staff profile also disables login access (BR-STF).
        jdbc.update(
            "UPDATE users SET status=?, updated_at=strftime('%Y-%m-%dT%H:%M:%SZ','now') WHERE id=?",
            if (active) "ACTIVE" else "DISABLED", staff.userId
        )
        return requireStaffInBusiness(businessId, staffId)
    }

    @Transactional
    fun replaceStaffServices(
        providerId: Long, businessId: Long, staffId: Long, serviceIds: List<Long>
    ): StaffResponse {
        val business = businessService.requireOwned(providerId, businessId)
        if (business.domain != "BEAUTY") {
            badRequest("DOMAIN_MISMATCH", "Food & Drink staff cannot be assigned Beauty services.")
        }
        requireStaffInBusiness(businessId, staffId)
        val distinct = serviceIds.distinct()
        if (distinct.size > 100) badRequest("VALIDATION_ERROR", "Too many services.")
        distinct.forEach { serviceId ->
            val exists = jdbc.queryForObject(
                "SELECT COUNT(*) FROM services WHERE id=? AND business_id=?",
                Int::class.java, serviceId, businessId
            ) ?: 0
            if (exists == 0) badRequest("VALIDATION_ERROR", "Service $serviceId does not belong to this business.")
        }
        jdbc.update("DELETE FROM staff_services WHERE staff_id=?", staffId)
        distinct.forEach { serviceId ->
            jdbc.update(
                "INSERT INTO staff_services(staff_id, service_id, business_id) VALUES (?,?,?)",
                staffId, serviceId, businessId
            )
        }
        return requireStaffInBusiness(businessId, staffId)
    }

    fun staffHours(staffId: Long): List<HourEntry> =
        jdbc.query(
            "SELECT day_of_week, start_time, end_time FROM staff_working_hours WHERE staff_id=? ORDER BY day_of_week",
            { rs, _ -> HourEntry(rs.getInt(1), rs.getString(2), rs.getString(3)) }, staffId
        )

    @Transactional
    fun replaceStaffHours(
        providerId: Long, businessId: Long, staffId: Long, request: StaffHoursRequest
    ): List<HourEntry> {
        val business = businessService.requireOwned(providerId, businessId)
        if (business.domain != "BEAUTY") {
            badRequest("DOMAIN_MISMATCH", "Staff working hours apply to Beauty businesses.")
        }
        requireStaffInBusiness(businessId, staffId)
        validateHours(request.hours.map { Triple(it.dayOfWeek, it.openTime, it.closeTime) })
        jdbc.update("DELETE FROM staff_working_hours WHERE staff_id=?", staffId)
        request.hours.forEach {
            jdbc.update(
                "INSERT INTO staff_working_hours(staff_id, day_of_week, start_time, end_time) VALUES (?,?,?,?)",
                staffId, it.dayOfWeek, it.openTime, it.closeTime
            )
        }
        return staffHours(staffId)
    }

    // ---------- Dining ----------
    fun diningAreas(businessId: Long, activeOnly: Boolean): List<DiningAreaResponse> {
        val sql = "SELECT id,business_id,name,is_active FROM dining_areas WHERE business_id=?" +
            (if (activeOnly) " AND is_active=1" else "") + " ORDER BY id"
        return jdbc.query(sql, { rs, _ ->
            DiningAreaResponse(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getInt(4) == 1)
        }, businessId)
    }

    @Transactional
    fun createDiningArea(providerId: Long, businessId: Long, r: DiningAreaRequest): DiningAreaResponse {
        val business = businessService.requireOwned(providerId, businessId)
        if (business.domain != "FOOD_DRINK") {
            badRequest("DOMAIN_MISMATCH", "Dining areas require a Food & Drink business.")
        }
        val kh = GeneratedKeyHolder()
        try {
            jdbc.update({ conn ->
                conn.prepareStatement(
                    "INSERT INTO dining_areas(business_id,name) VALUES (?,?)",
                    Statement.RETURN_GENERATED_KEYS
                ).apply { setLong(1, businessId); setString(2, r.name.trim()) }
            }, kh)
        } catch (e: org.springframework.dao.DataIntegrityViolationException) {
            conflict("DUPLICATE_RESOURCE", "A dining area with this name already exists.")
        }
        return diningAreas(businessId, false).first { it.id == kh.key!!.toLong() }
    }

    @Transactional
    fun updateDiningArea(
        providerId: Long, businessId: Long, areaId: Long, r: DiningAreaRequest
    ): DiningAreaResponse {
        businessService.requireOwned(providerId, businessId)
        val updated = try {
            jdbc.update(
                "UPDATE dining_areas SET name=? WHERE id=? AND business_id=?",
                r.name.trim(), areaId, businessId
            )
        } catch (e: org.springframework.dao.DataIntegrityViolationException) {
            conflict("DUPLICATE_RESOURCE", "A dining area with this name already exists.")
        }
        if (updated == 0) notFound("Dining area")
        return diningAreas(businessId, false).first { it.id == areaId }
    }

    @Transactional
    fun setDiningAreaActive(
        providerId: Long, businessId: Long, areaId: Long, active: Boolean
    ): DiningAreaResponse {
        businessService.requireOwned(providerId, businessId)
        val updated = jdbc.update(
            "UPDATE dining_areas SET is_active=? WHERE id=? AND business_id=?",
            if (active) 1 else 0, areaId, businessId
        )
        if (updated == 0) notFound("Dining area")
        return diningAreas(businessId, false).first { it.id == areaId }
    }

    fun diningTables(businessId: Long): List<DiningTableResponse> =
        jdbc.query(
            "SELECT id,business_id,dining_area_id,code,capacity,is_active FROM dining_tables WHERE business_id=? ORDER BY dining_area_id, capacity, id",
            { rs, _ ->
                DiningTableResponse(
                    rs.getLong(1), rs.getLong(2), rs.getLong(3),
                    rs.getString(4), rs.getInt(5), rs.getInt(6) == 1
                )
            }, businessId
        )

    private fun requireArea(businessId: Long, areaId: Long) {
        val exists = jdbc.queryForObject(
            "SELECT COUNT(*) FROM dining_areas WHERE id=? AND business_id=?",
            Int::class.java, areaId, businessId
        ) ?: 0
        if (exists == 0) badRequest("VALIDATION_ERROR", "diningAreaId does not belong to this business.")
    }

    @Transactional
    fun createDiningTable(providerId: Long, businessId: Long, r: DiningTableRequest): DiningTableResponse {
        val business = businessService.requireOwned(providerId, businessId)
        if (business.domain != "FOOD_DRINK") {
            badRequest("DOMAIN_MISMATCH", "Dining tables require a Food & Drink business.")
        }
        requireArea(businessId, r.diningAreaId)
        if (r.capacity > 100) badRequest("VALIDATION_ERROR", "capacity is too large.")
        val kh = GeneratedKeyHolder()
        try {
            jdbc.update({ conn ->
                conn.prepareStatement(
                    "INSERT INTO dining_tables(business_id,dining_area_id,code,capacity) VALUES (?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS
                ).apply {
                    setLong(1, businessId); setLong(2, r.diningAreaId)
                    setString(3, r.code.trim()); setInt(4, r.capacity)
                }
            }, kh)
        } catch (e: org.springframework.dao.DataIntegrityViolationException) {
            conflict("DUPLICATE_RESOURCE", "A table with this code already exists.")
        }
        return diningTables(businessId).first { it.id == kh.key!!.toLong() }
    }

    @Transactional
    fun updateDiningTable(
        providerId: Long, businessId: Long, tableId: Long, r: DiningTableRequest
    ): DiningTableResponse {
        businessService.requireOwned(providerId, businessId)
        requireArea(businessId, r.diningAreaId)
        if (r.capacity > 100) badRequest("VALIDATION_ERROR", "capacity is too large.")
        val updated = try {
            jdbc.update(
                "UPDATE dining_tables SET dining_area_id=?,code=?,capacity=? WHERE id=? AND business_id=?",
                r.diningAreaId, r.code.trim(), r.capacity, tableId, businessId
            )
        } catch (e: org.springframework.dao.DataIntegrityViolationException) {
            conflict("DUPLICATE_RESOURCE", "A table with this code already exists.")
        }
        if (updated == 0) notFound("Dining table")
        return diningTables(businessId).first { it.id == tableId }
    }

    @Transactional
    fun setDiningTableActive(
        providerId: Long, businessId: Long, tableId: Long, active: Boolean
    ): DiningTableResponse {
        businessService.requireOwned(providerId, businessId)
        val updated = jdbc.update(
            "UPDATE dining_tables SET is_active=? WHERE id=? AND business_id=?",
            if (active) 1 else 0, tableId, businessId
        )
        if (updated == 0) notFound("Dining table")
        return diningTables(businessId).first { it.id == tableId }
    }

    // ---------- Menu preview ----------
    fun menuPreviews(businessId: Long): List<ImageResponse> =
        jdbc.query(
            "SELECT id,business_id,image_url,sort_order FROM menu_preview_images WHERE business_id=? ORDER BY sort_order,id",
            { rs, _ -> ImageResponse(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getInt(4)) },
            businessId
        )

    @Transactional
    fun addMenuPreview(providerId: Long, businessId: Long, r: ImageRequest): ImageResponse {
        val business = businessService.requireOwned(providerId, businessId)
        if (business.domain != "FOOD_DRINK") {
            badRequest("DOMAIN_MISMATCH", "Menu previews require a Food & Drink business.")
        }
        requireValidImageUrl(r.imageUrl)
        val kh = GeneratedKeyHolder()
        jdbc.update({ conn ->
            conn.prepareStatement(
                "INSERT INTO menu_preview_images(business_id,image_url,sort_order) VALUES (?,?,?)",
                Statement.RETURN_GENERATED_KEYS
            ).apply {
                setLong(1, businessId); setString(2, r.imageUrl.trim()); setInt(3, r.sortOrder)
            }
        }, kh)
        return ImageResponse(kh.key!!.toLong(), businessId, r.imageUrl.trim(), r.sortOrder)
    }

    @Transactional
    fun deleteMenuPreview(providerId: Long, businessId: Long, imageId: Long) {
        businessService.requireOwned(providerId, businessId)
        val deleted = jdbc.update(
            "DELETE FROM menu_preview_images WHERE id=? AND business_id=?", imageId, businessId
        )
        if (deleted == 0) notFound("Menu preview image")
    }
}

@RestController
@RequestMapping("/api/v1/provider/businesses/{businessId}")
class ProviderCatalogController(
    private val actor: CurrentActor,
    private val catalog: CatalogService,
    private val accountService: AccountService
) {
    @GetMapping("/services")
    fun services(@PathVariable businessId: Long): List<ServiceResponse> {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return catalog.services(owned(provider.id, businessId), false)
    }

    @PostMapping("/services")
    fun createService(
        @PathVariable businessId: Long, @Valid @RequestBody request: ServiceRequest
    ): ResponseEntity<ServiceResponse> {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(catalog.createService(provider.id, businessId, request))
    }

    @PutMapping("/services/{serviceId}")
    fun updateService(
        @PathVariable businessId: Long, @PathVariable serviceId: Long,
        @Valid @RequestBody request: ServiceRequest
    ): ServiceResponse {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return catalog.updateService(provider.id, businessId, serviceId, request)
    }

    @PatchMapping("/services/{serviceId}/active")
    fun setServiceActive(
        @PathVariable businessId: Long, @PathVariable serviceId: Long,
        @RequestBody request: ActiveRequest
    ): ServiceResponse {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return catalog.setServiceActive(provider.id, businessId, serviceId, request.isActive)
    }

    @GetMapping("/staff")
    fun staff(@PathVariable businessId: Long): List<StaffResponse> {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return catalog.staffList(owned(provider.id, businessId), false)
    }

    @PostMapping("/staff")
    fun createStaff(
        @PathVariable businessId: Long,
        @Valid @RequestBody request: ProvisionAccountRequest
    ): ResponseEntity<StaffResponse> {
        val provider = actor.requireRole(UserRole.PROVIDER)
        val (_, profileId) = accountService.createStaffAccount(provider.id, businessId, request)
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(catalog.requireStaffInBusiness(businessId, profileId))
    }

    @PatchMapping("/staff/{staffId}/active")
    fun setStaffActive(
        @PathVariable businessId: Long, @PathVariable staffId: Long,
        @RequestBody request: ActiveRequest
    ): StaffResponse {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return catalog.setStaffActive(provider.id, businessId, staffId, request.isActive)
    }

    @PutMapping("/staff/{staffId}/services")
    fun replaceStaffServices(
        @PathVariable businessId: Long, @PathVariable staffId: Long,
        @RequestBody request: StaffServicesRequest
    ): StaffResponse {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return catalog.replaceStaffServices(provider.id, businessId, staffId, request.serviceIds)
    }

    @GetMapping("/staff/{staffId}/working-hours")
    fun staffHours(@PathVariable businessId: Long, @PathVariable staffId: Long): List<HourEntry> {
        val provider = actor.requireRole(UserRole.PROVIDER)
        catalog.requireStaffInBusiness(owned(provider.id, businessId), staffId)
        return catalog.staffHours(staffId)
    }

    @PutMapping("/staff/{staffId}/working-hours")
    fun replaceStaffHours(
        @PathVariable businessId: Long, @PathVariable staffId: Long,
        @RequestBody request: StaffHoursRequest
    ): List<HourEntry> {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return catalog.replaceStaffHours(provider.id, businessId, staffId, request)
    }

    @GetMapping("/dining-areas")
    fun diningAreas(@PathVariable businessId: Long): List<DiningAreaResponse> {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return catalog.diningAreas(owned(provider.id, businessId), false)
    }

    @PostMapping("/dining-areas")
    fun createDiningArea(
        @PathVariable businessId: Long, @Valid @RequestBody request: DiningAreaRequest
    ): ResponseEntity<DiningAreaResponse> {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(catalog.createDiningArea(provider.id, businessId, request))
    }

    @PutMapping("/dining-areas/{areaId}")
    fun updateDiningArea(
        @PathVariable businessId: Long, @PathVariable areaId: Long,
        @Valid @RequestBody request: DiningAreaRequest
    ): DiningAreaResponse {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return catalog.updateDiningArea(provider.id, businessId, areaId, request)
    }

    @PatchMapping("/dining-areas/{areaId}/active")
    fun setDiningAreaActive(
        @PathVariable businessId: Long, @PathVariable areaId: Long,
        @RequestBody request: ActiveRequest
    ): DiningAreaResponse {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return catalog.setDiningAreaActive(provider.id, businessId, areaId, request.isActive)
    }

    @GetMapping("/dining-tables")
    fun diningTables(@PathVariable businessId: Long): List<DiningTableResponse> {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return catalog.diningTables(owned(provider.id, businessId))
    }

    @PostMapping("/dining-tables")
    fun createDiningTable(
        @PathVariable businessId: Long, @Valid @RequestBody request: DiningTableRequest
    ): ResponseEntity<DiningTableResponse> {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(catalog.createDiningTable(provider.id, businessId, request))
    }

    @PutMapping("/dining-tables/{tableId}")
    fun updateDiningTable(
        @PathVariable businessId: Long, @PathVariable tableId: Long,
        @Valid @RequestBody request: DiningTableRequest
    ): DiningTableResponse {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return catalog.updateDiningTable(provider.id, businessId, tableId, request)
    }

    @PatchMapping("/dining-tables/{tableId}/active")
    fun setDiningTableActive(
        @PathVariable businessId: Long, @PathVariable tableId: Long,
        @RequestBody request: ActiveRequest
    ): DiningTableResponse {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return catalog.setDiningTableActive(provider.id, businessId, tableId, request.isActive)
    }

    @GetMapping("/menu-previews")
    fun menuPreviews(@PathVariable businessId: Long): List<ImageResponse> {
        val provider = actor.requireRole(UserRole.PROVIDER)
        owned(provider.id, businessId)
        return catalog.menuPreviews(businessId)
    }

    @PostMapping("/menu-previews")
    fun addMenuPreview(
        @PathVariable businessId: Long, @Valid @RequestBody request: ImageRequest
    ): ResponseEntity<ImageResponse> {
        val provider = actor.requireRole(UserRole.PROVIDER)
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(catalog.addMenuPreview(provider.id, businessId, request))
    }

    @DeleteMapping("/menu-previews/{imageId}")
    fun deleteMenuPreview(
        @PathVariable businessId: Long, @PathVariable imageId: Long
    ): ResponseEntity<Void> {
        val provider = actor.requireRole(UserRole.PROVIDER)
        catalog.deleteMenuPreview(provider.id, businessId, imageId)
        return ResponseEntity.noContent().build()
    }

    private fun owned(providerId: Long, businessId: Long): Long {
        // Ownership check via a lightweight query through CatalogService's business service.
        catalog.staffList(businessId, false) // ensures business-scoped query path exists
        val owner = ownerOf(businessId) ?: notFound("Business")
        if (owner != providerId) {
            throw com.zevra.backend.common.DomainException(
                "ACCESS_DENIED", HttpStatus.FORBIDDEN,
                "You do not have permission to access this resource."
            )
        }
        return businessId
    }

    @org.springframework.beans.factory.annotation.Autowired
    private lateinit var jdbc: JdbcTemplate

    private fun ownerOf(businessId: Long): Long? =
        jdbc.query(
            "SELECT provider_id FROM businesses WHERE id=?",
            { rs, _ -> rs.getLong(1) }, businessId
        ).firstOrNull()
}
