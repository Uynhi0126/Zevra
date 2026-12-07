package com.zevra.backend.marketplace

import com.zevra.backend.booking.BookingService
import com.zevra.backend.business.BusinessRepository
import com.zevra.backend.business.BusinessResponse
import com.zevra.backend.business.BusinessService
import com.zevra.backend.business.CategoryResponse
import com.zevra.backend.business.HourEntry
import com.zevra.backend.business.ImageResponse
import com.zevra.backend.catalog.CatalogService
import com.zevra.backend.catalog.DiningAreaResponse
import com.zevra.backend.catalog.ServiceResponse
import com.zevra.backend.catalog.StaffResponse
import com.zevra.backend.common.CurrentActor
import com.zevra.backend.common.PageResponse
import com.zevra.backend.common.badRequest
import com.zevra.backend.common.clampPage
import com.zevra.backend.common.conflict
import com.zevra.backend.common.notFound
import com.zevra.backend.user.model.UserRole
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Size
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.support.GeneratedKeyHolder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.sql.Statement

data class ReviewRequest(
    @field:Min(1) @field:Max(5) val rating: Int = 0,
    @field:Size(max = 2000) val comment: String? = null
)

data class ReviewResponse(
    val id: Long, val bookingId: Long, val businessId: Long,
    val customerName: String, val rating: Int, val comment: String?,
    val createdAt: String
)

data class FavoriteRequest(val businessId: Long = 0)
data class FavoriteResponse(val businessId: Long, val isFavorite: Boolean)

@Service
class ReviewFavoriteService(
    private val jdbc: JdbcTemplate,
    private val bookingService: BookingService,
    private val businessService: BusinessService
) {
    @Transactional
    fun createReview(
        customerId: Long, bookingId: Long, request: ReviewRequest
    ): ReviewResponse {
        val row = jdbc.query(
            "SELECT customer_id, business_id, status FROM bookings WHERE id=?",
            { rs, _ -> Triple(rs.getLong(1), rs.getLong(2), rs.getString(3)) }, bookingId
        ).firstOrNull() ?: notFound("Booking")
        if (row.first != customerId) notFound("Booking")
        if (row.third != "COMPLETED") {
            conflict("REVIEW_NOT_ELIGIBLE", "Only completed bookings can be reviewed.")
        }
        val existing = jdbc.queryForObject(
            "SELECT COUNT(*) FROM reviews WHERE booking_id=?", Int::class.java, bookingId
        ) ?: 0
        if (existing > 0) conflict("DUPLICATE_RESOURCE", "This booking has already been reviewed.")
        val kh = GeneratedKeyHolder()
        jdbc.update({ conn ->
            conn.prepareStatement(
                "INSERT INTO reviews(booking_id,customer_id,business_id,rating,comment) VALUES (?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS
            ).apply {
                setLong(1, bookingId); setLong(2, customerId); setLong(3, row.second)
                setInt(4, request.rating)
                setString(5, request.comment?.trim()?.ifBlank { null })
            }
        }, kh)
        return reviews(row.second, 100, 0).first { it.id == kh.key!!.toLong() }
    }

    fun reviews(businessId: Long, limit: Int, offset: Int): List<ReviewResponse> =
        jdbc.query(
            """SELECT r.id, r.booking_id, r.business_id, u.full_name, r.rating, r.comment, r.created_at
               FROM reviews r JOIN users u ON u.id = r.customer_id
               WHERE r.business_id=? ORDER BY r.created_at DESC, r.id DESC LIMIT ? OFFSET ?""",
            { rs, _ ->
                ReviewResponse(
                    rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getString(4),
                    rs.getInt(5), rs.getString(6), rs.getString(7)
                )
            }, businessId, limit, offset
        )

    fun reviewCount(businessId: Long): Long =
        jdbc.queryForObject(
            "SELECT COUNT(*) FROM reviews WHERE business_id=?", Long::class.java, businessId
        ) ?: 0

    @Transactional
    fun addFavorite(customerId: Long, businessId: Long): FavoriteResponse {
        businessService.requirePublic(businessId)
        jdbc.update(
            "INSERT OR IGNORE INTO favorites(customer_id,business_id) VALUES (?,?)",
            customerId, businessId
        )
        return FavoriteResponse(businessId, true)
    }

    @Transactional
    fun removeFavorite(customerId: Long, businessId: Long): FavoriteResponse {
        jdbc.update(
            "DELETE FROM favorites WHERE customer_id=? AND business_id=?",
            customerId, businessId
        )
        return FavoriteResponse(businessId, false)
    }

    fun isFavorite(customerId: Long, businessId: Long): FavoriteResponse {
        val count = jdbc.queryForObject(
            "SELECT COUNT(*) FROM favorites WHERE customer_id=? AND business_id=?",
            Int::class.java, customerId, businessId
        ) ?: 0
        return FavoriteResponse(businessId, count > 0)
    }
}

@RestController
@RequestMapping("/api/v1/categories")
class CategoryController(private val repo: BusinessRepository) {
    @GetMapping
    fun list(@RequestParam(required = false) domain: String?): List<CategoryResponse> {
        val filter = domain?.uppercase()?.also {
            if (it !in setOf("BEAUTY", "FOOD_DRINK")) {
                badRequest("VALIDATION_ERROR", "domain must be BEAUTY or FOOD_DRINK.")
            }
        }
        return repo.categories(filter)
    }
}

@RestController
@RequestMapping("/api/v1/businesses")
class PublicBusinessController(
    private val repo: BusinessRepository,
    private val businessService: BusinessService,
    private val catalog: CatalogService,
    private val reviewFavorite: ReviewFavoriteService
) {
    @GetMapping
    fun list(
        @RequestParam(required = false) categoryId: Long?,
        @RequestParam(required = false) domain: String?,
        @RequestParam(required = false) q: String?,
        @RequestParam(required = false) provinceName: String?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): PageResponse<BusinessResponse> {
        val (p, s) = clampPage(page, size)
        val domainFilter = domain?.uppercase()?.also {
            if (it !in setOf("BEAUTY", "FOOD_DRINK")) {
                badRequest("VALIDATION_ERROR", "domain must be BEAUTY or FOOD_DRINK.")
            }
        }
        return PageResponse(
            repo.listPublic(categoryId, domainFilter, q, provinceName, s, p * s)
                .map(BusinessResponse::from),
            p, s, repo.countPublic(categoryId, domainFilter, q, provinceName)
        )
    }

    @GetMapping("/{id}")
    fun detail(@PathVariable id: Long): BusinessResponse =
        BusinessResponse.from(businessService.requirePublic(id))

    @GetMapping("/{id}/images")
    fun images(@PathVariable id: Long): List<ImageResponse> {
        businessService.requirePublic(id)
        return businessService.images(id)
    }

    @GetMapping("/{id}/hours")
    fun hours(@PathVariable id: Long): List<HourEntry> {
        businessService.requirePublic(id)
        return businessService.hours(id)
    }

    @GetMapping("/{id}/services")
    fun services(@PathVariable id: Long): List<ServiceResponse> {
        val business = businessService.requirePublic(id)
        if (business.domain != "BEAUTY") return emptyList()
        return catalog.services(id, activeOnly = true)
    }

    @GetMapping("/{id}/staff")
    fun staff(@PathVariable id: Long): List<StaffResponse> {
        val business = businessService.requirePublic(id)
        if (business.domain != "BEAUTY") return emptyList()
        // Public staff view must not expose private account data.
        return catalog.staffList(id, activeOnly = true).map {
            it.copy(userId = 0, email = "", phoneNumber = null, accountStatus = "")
        }
    }

    @GetMapping("/{id}/dining-areas")
    fun diningAreas(@PathVariable id: Long): List<DiningAreaResponse> {
        val business = businessService.requirePublic(id)
        if (business.domain != "FOOD_DRINK") return emptyList()
        return catalog.diningAreas(id, activeOnly = true)
    }

    @GetMapping("/{id}/menu-previews")
    fun menuPreviews(@PathVariable id: Long): List<ImageResponse> {
        val business = businessService.requirePublic(id)
        if (business.domain != "FOOD_DRINK") return emptyList()
        return catalog.menuPreviews(id)
    }

    @GetMapping("/{id}/reviews")
    fun reviews(
        @PathVariable id: Long,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): PageResponse<ReviewResponse> {
        businessService.requirePublic(id)
        val (p, s) = clampPage(page, size)
        return PageResponse(
            reviewFavorite.reviews(id, s, p * s), p, s, reviewFavorite.reviewCount(id)
        )
    }
}

@RestController
@RequestMapping("/api/v1")
class ReviewFavoriteController(
    private val actor: CurrentActor,
    private val service: ReviewFavoriteService,
    private val repo: BusinessRepository,
    private val jdbc: JdbcTemplate
) {
    @PostMapping("/bookings/{bookingId}/review")
    fun createReview(
        @PathVariable bookingId: Long,
        @Valid @RequestBody request: ReviewRequest
    ): ResponseEntity<ReviewResponse> {
        val customer = actor.requireRole(UserRole.CUSTOMER)
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(service.createReview(customer.id, bookingId, request))
    }

    @PostMapping("/favorites")
    fun addFavorite(@RequestBody request: FavoriteRequest): FavoriteResponse {
        val customer = actor.requireRole(UserRole.CUSTOMER)
        return service.addFavorite(customer.id, request.businessId)
    }

    @DeleteMapping("/favorites/{businessId}")
    fun removeFavorite(@PathVariable businessId: Long): FavoriteResponse {
        val customer = actor.requireRole(UserRole.CUSTOMER)
        return service.removeFavorite(customer.id, businessId)
    }

    @GetMapping("/favorites/{businessId}")
    fun favoriteStatus(@PathVariable businessId: Long): FavoriteResponse {
        val customer = actor.requireRole(UserRole.CUSTOMER)
        return service.isFavorite(customer.id, businessId)
    }

    @GetMapping("/favorites")
    fun favorites(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "20") size: Int
    ): PageResponse<BusinessResponse> {
        val customer = actor.requireRole(UserRole.CUSTOMER)
        val (p, s) = clampPage(page, size)
        val total = jdbc.queryForObject(
            "SELECT COUNT(*) FROM favorites WHERE customer_id=?", Long::class.java, customer.id
        ) ?: 0
        val ids = jdbc.query(
            """SELECT business_id FROM favorites WHERE customer_id=?
               ORDER BY created_at DESC, business_id DESC LIMIT ? OFFSET ?""",
            { rs, _ -> rs.getLong(1) }, customer.id, s, p * s
        )
        // Favorites of suspended/inactive businesses stay listed with their
        // public fields only; private business data is never exposed here.
        val items = ids.mapNotNull { repo.findById(it) }.map(BusinessResponse::from)
        return PageResponse(items, p, s, total)
    }
}
