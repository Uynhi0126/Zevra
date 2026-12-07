package com.zevra.android.data.remote

import com.zevra.android.domain.model.AvailabilityCheck
import com.zevra.android.domain.model.Booking
import com.zevra.android.domain.model.BookingHistoryEvent
import com.zevra.android.domain.model.BookingService
import com.zevra.android.domain.model.BookingStatus
import com.zevra.android.domain.model.Business
import com.zevra.android.domain.model.BusinessStatus
import com.zevra.android.domain.model.Category
import com.zevra.android.domain.model.DiningArea
import com.zevra.android.domain.model.DiningAreaType
import com.zevra.android.domain.model.DomainType
import com.zevra.android.domain.model.Review
import com.zevra.android.domain.model.Service
import com.zevra.android.domain.model.Staff
import com.zevra.android.domain.model.StaffTier
import com.zevra.android.domain.model.TimeSlotAvailability
import com.zevra.android.domain.model.WorkingHour
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object ZevraTime {
    val ZONE: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")
    private val utcFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'").withZone(ZoneId.of("UTC"))

    fun today(): LocalDate = LocalDate.now(ZONE)

    fun nowLocalDateTime(): LocalDateTime = LocalDateTime.now(ZONE)

    fun toUtcIso(date: LocalDate, time: LocalTime): String {
        val instant = date.atTime(time).atZone(ZONE).toInstant().truncatedTo(ChronoUnit.SECONDS)
        return utcFormatter.format(instant)
    }

    fun parseToLocalDateTime(isoUtc: String): LocalDateTime {
        return runCatching {
            Instant.parse(isoUtc).atZone(ZONE).toLocalDateTime()
        }.getOrElse {
            runCatching { LocalDateTime.parse(isoUtc) }.getOrDefault(LocalDateTime.now(ZONE))
        }
    }

    fun parseToLocalDate(isoUtc: String): LocalDate = parseToLocalDateTime(isoUtc).toLocalDate()

    fun parseToLocalTime(isoUtc: String): LocalTime = parseToLocalDateTime(isoUtc).toLocalTime()
}

fun DomainType.toApiDomain(): String = when (this) {
    DomainType.BEAUTY_WELLNESS -> "BEAUTY"
    DomainType.FOOD_DRINK -> "FOOD_DRINK"
}

fun String.toDomainType(): DomainType = when (uppercase()) {
    "FOOD_DRINK" -> DomainType.FOOD_DRINK
    else -> DomainType.BEAUTY_WELLNESS
}

fun String.toBusinessStatus(): BusinessStatus = when (uppercase()) {
    "DRAFT" -> BusinessStatus.DRAFT
    "PENDING_APPROVAL", "PENDING" -> BusinessStatus.PENDING_APPROVAL
    "APPROVED" -> BusinessStatus.APPROVED
    "REJECTED" -> BusinessStatus.REJECTED
    "SUSPENDED" -> BusinessStatus.SUSPENDED
    else -> BusinessStatus.DRAFT
}

fun String.toBookingStatus(): BookingStatus = when (uppercase()) {
    "COMPLETED" -> BookingStatus.COMPLETED
    "CANCELLED" -> BookingStatus.CANCELLED
    else -> BookingStatus.CONFIRMED
}

fun BookingStatus.toApiStatus(): String = name

fun CategoryDto.toDomain(): Category = Category(
    id = id.toString(),
    name = name,
    domainType = domain.toDomainType(),
    description = ""
)

fun BusinessDto.isOsmDemoPlace(): Boolean {
    val desc = description.orEmpty()
    val phone = phoneNumber.orEmpty()
    val avatar = avatarUrl.orEmpty()
    return desc.contains("OpenStreetMap", ignoreCase = true) ||
        desc.contains("Địa điểm demo", ignoreCase = true) ||
        phone.contains("(demo)", ignoreCase = true) ||
        avatar.contains("zevra-demo-placeholder", ignoreCase = true)
}

fun String?.sanitizeRemoteImageUrl(): String {
    val trimmed = this?.trim().orEmpty()
    if (trimmed.isBlank()) return ""
    if (trimmed.contains("zevra-demo-placeholder", ignoreCase = true)) return ""
    if (!trimmed.startsWith("http://", ignoreCase = true) &&
        !trimmed.startsWith("https://", ignoreCase = true)
    ) {
        return ""
    }
    return trimmed
}

fun provinceNameToCityId(provinceName: String?): Int {
    val normalized = provinceName?.trim()?.lowercase().orEmpty()
    return when {
        normalized.contains("hồ chí minh") || normalized.contains("ho chi minh") -> 1
        normalized.contains("hà nội") || normalized.contains("ha noi") -> 2
        normalized.contains("đà nẵng") || normalized.contains("da nang") -> 3
        normalized.contains("nha trang") || normalized.contains("khánh hòa") -> 4
        else -> 0
    }
}

fun BusinessDto.toDomain(
    images: List<ImageDto> = emptyList(),
    hours: List<HourEntryDto> = emptyList(),
    services: List<ServiceDto> = emptyList(),
    staff: List<StaffDto> = emptyList(),
    diningAreas: List<DiningAreaDto> = emptyList(),
    menuPreviews: List<ImageDto> = emptyList()
): Business {
    val demo = isOsmDemoPlace()
    val sanitizedAvatar = avatarUrl.sanitizeRemoteImageUrl()
    val sanitizedGallery = images
        .sortedBy { it.sortOrder }
        .map { it.imageUrl.sanitizeRemoteImageUrl() }
        .filter { it.isNotBlank() }
    val sanitizedMenus = menuPreviews
        .sortedBy { it.sortOrder }
        .map { it.imageUrl.sanitizeRemoteImageUrl() }
        .filter { it.isNotBlank() }

    val coverUrl = sanitizedAvatar.ifBlank { sanitizedGallery.firstOrNull().orEmpty() }
    val gallery = if (sanitizedGallery.isNotEmpty()) {
        sanitizedGallery
    } else if (coverUrl.isNotBlank()) {
        listOf(coverUrl)
    } else {
        emptyList()
    }

    val sanitizedPhone = if (demo) {
        ""
    } else {
        phoneNumber?.trim().orEmpty()
    }

    val mappedServices = services.map { it.toDomain(categoryName) }
    val mappedStaff = staff.map { it.toDomain() }
    val mappedAreas = diningAreas.map { it.toDomain() }
    val mappedHours = hours.mapNotNull { it.toDomain() }

    val startingPrice = mappedServices.filter { it.isActive }.minOfOrNull { it.priceVnd } ?: 0L
    val ward = wardName?.trim()
        ?.takeUnless { it.equals("Chưa xác định phường/xã", ignoreCase = true) }
        .orEmpty()
    val province = provinceName?.trim().orEmpty()

    return Business(
        id = id.toString(),
        providerId = providerId.toString(),
        name = name,
        tagline = if (demo) "Địa điểm demo · Nguồn OpenStreetMap" else categoryName,
        domainType = domain.toDomainType(),
        categoryId = categoryId.toString(),
        categoryName = categoryName,
        cityId = provinceNameToCityId(province),
        provinceName = province,
        address = addressDetail?.trim().orEmpty(),
        ward = ward,
        district = province,
        latitude = latitude ?: 0.0,
        longitude = longitude ?: 0.0,
        rating = ratingAvg,
        reviewCount = ratingCount.toInt(),
        priceTier = "",
        startingPriceVnd = startingPrice,
        coverImageUrl = coverUrl,
        galleryImages = gallery,
        menuPreviewImages = sanitizedMenus,
        description = description?.trim().orEmpty(),
        phone = sanitizedPhone,
        cuisines = emptyList(),
        features = if (demo) listOf("Địa điểm demo", "Nguồn OpenStreetMap") else emptyList(),
        workingHours = mappedHours,
        services = mappedServices,
        staff = mappedStaff,
        diningAreas = mappedAreas,
        status = status.toBusinessStatus(),
        isActive = isActive,
        isPopular = !demo && ratingCount > 0,
        isRecommended = true,
        isDemo = demo
    )
}

fun HourEntryDto.toDomain(): WorkingHour? {
    if (dayOfWeek !in 1..7) return null
    val open = runCatching { LocalTime.parse(openTime) }.getOrNull() ?: return null
    val close = runCatching { LocalTime.parse(closeTime) }.getOrNull() ?: return null
    return WorkingHour(
        dayOfWeek = DayOfWeek.of(dayOfWeek),
        openTime = open,
        closeTime = close,
        isClosed = false
    )
}

fun ServiceDto.toDomain(categoryName: String = "Dịch vụ"): Service = Service(
    id = id.toString(),
    businessId = businessId.toString(),
    name = name,
    description = description?.trim().orEmpty(),
    durationMinutes = durationMinutes,
    priceVnd = priceVnd,
    categoryName = categoryName,
    imageUrl = imageUrl.sanitizeRemoteImageUrl(),
    isPopular = false,
    isActive = isActive
)

fun StaffDto.toDomain(): Staff = Staff(
    id = id.toString(),
    businessId = businessId.toString(),
    name = fullName,
    role = "Chuyên viên",
    tier = StaffTier.SENIOR,
    rating = 0.0,
    reviewCount = 0,
    experienceYears = 0,
    avatarUrl = avatarUrl.sanitizeRemoteImageUrl(),
    bio = "",
    qualifiedServiceIds = serviceIds.map { it.toString() },
    workingHours = emptyList(),
    isAvailable = isActive
)

fun DiningAreaDto.toDomain(): DiningArea {
    val lower = name.lowercase()
    val inferredType = when {
        lower.contains("ngoài trời") || lower.contains("outdoor") || lower.contains("sân vườn") || lower.contains("garden") ->
            DiningAreaType.OUTDOOR
        lower.contains("sân thượng") || lower.contains("ban công") || lower.contains("terrace") || lower.contains("rooftop") ->
            DiningAreaType.TERRACE
        else -> DiningAreaType.INDOOR
    }
    return DiningArea(
        id = id.toString(),
        businessId = businessId.toString(),
        type = inferredType,
        name = name,
        description = "",
        maxTableCapacity = 0,
        totalTables = 0,
        tables = emptyList(),
        isAvailable = isActive
    )
}

fun SlotDto.toDomain(): TimeSlotAvailability {
    val localTime = ZevraTime.parseToLocalTime(startAt)
    return TimeSlotAvailability(
        time = localTime,
        isAvailable = available,
        unavailableReason = if (available) null else "Không còn chỗ trống",
        startAtUtc = startAt,
        endAtUtc = endAt
    )
}

fun AvailabilityDto.toDomain(): AvailabilityCheck = AvailabilityCheck(
    available = available,
    startAtUtc = startAt,
    endAtUtc = endAt,
    durationMinutes = durationMinutes,
    totalPriceVnd = totalPriceVnd,
    reasonCode = reasonCode
)

fun BookingDto.toDomain(): Booking {
    val startLocal = ZevraTime.parseToLocalDateTime(startAt)
    val endLocal = ZevraTime.parseToLocalDateTime(endAt)
    val createdLocal = ZevraTime.parseToLocalDateTime(createdAt)
    val domain = bookingType.toDomainType()

    return Booking(
        id = id.toString(),
        bookingCode = "ZVR-${id.toString().padStart(5, '0')}",
        customerId = customerId.toString(),
        businessId = businessId.toString(),
        businessName = businessName,
        businessImageUrl = "",
        businessAddress = "",
        businessWard = "",
        businessDistrict = "",
        businessCityId = 0,
        businessCityName = "",
        businessCategory = if (domain == DomainType.BEAUTY_WELLNESS) "Làm đẹp" else "Ẩm thực",
        domainType = domain,
        services = services.map {
            BookingService(
                serviceId = it.serviceId.toString(),
                serviceName = it.serviceName,
                durationMinutes = it.durationMinutes,
                priceVnd = it.priceVnd
            )
        },
        staffId = staffId?.toString(),
        staffName = staffName,
        staffRole = if (staffName != null) "Chuyên viên" else null,
        staffAvatarUrl = null,
        guestCount = partySize,
        diningAreaId = diningAreaId?.toString(),
        diningAreaType = null,
        diningAreaName = diningAreaId?.let { "Khu vực #$it" },
        diningTableId = diningTableId?.toString(),
        date = startLocal.toLocalDate(),
        startTime = startLocal.toLocalTime(),
        endTime = endLocal.toLocalTime(),
        totalDurationMinutes = durationMinutes,
        totalPriceVnd = totalPriceVnd ?: 0L,
        status = status.toBookingStatus(),
        specialRequests = null,
        createdAt = createdLocal
    )
}

fun BookingHistoryDto.toDomain(): BookingHistoryEvent = BookingHistoryEvent(
    id = id.toString(),
    bookingId = bookingId.toString(),
    eventType = eventType,
    actorUserId = actorUserId.toString(),
    actorRole = actorRole,
    oldStatus = oldStatus,
    newStatus = newStatus,
    oldStaffId = oldStaffId?.toString(),
    newStaffId = newStaffId?.toString(),
    reason = reason?.trim()?.takeIf { it.isNotBlank() },
    createdAt = ZevraTime.parseToLocalDateTime(createdAt)
)

fun ReviewDto.toDomain(businessName: String = ""): Review = Review(
    id = id.toString(),
    bookingId = bookingId.toString(),
    businessId = businessId.toString(),
    businessName = businessName,
    userId = "",
    userName = customerName,
    userAvatarUrl = "",
    rating = rating.toDouble(),
    comment = comment.orEmpty(),
    date = ZevraTime.parseToLocalDate(createdAt),
    tag = null
)
