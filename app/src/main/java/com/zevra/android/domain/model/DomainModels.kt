package com.zevra.android.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

enum class DomainType(val label: String) {
    BEAUTY_WELLNESS("Làm đẹp"),
    FOOD_DRINK("Ẩm thực")
}

enum class UserRole {
    CUSTOMER,
    STAFF,
    PROVIDER,
    ADMIN
}

enum class BusinessStatus {
    DRAFT,
    PENDING_APPROVAL,
    APPROVED,
    REJECTED,
    SUSPENDED
}

enum class StaffTier(val label: String) {
    SENIOR("Cao cấp"),
    JUNIOR("Chuyên viên")
}

enum class DiningAreaType(val label: String) {
    INDOOR("Trong nhà"),
    OUTDOOR("Ngoài trời"),
    TERRACE("Ban công / Sân thượng")
}

enum class BookingStatus(val label: String) {
    CONFIRMED("Đã xác nhận"),
    COMPLETED("Hoàn thành"),
    CANCELLED("Đã hủy")
}

enum class SortOption(val label: String) {
    RECOMMENDED("Gợi ý hàng đầu"),
    HIGHEST_RATED("Đánh giá cao nhất"),
    PRICE_LOW_TO_HIGH("Giá: Thấp đến Cao"),
    PRICE_HIGH_TO_LOW("Giá: Cao đến Thấp"),
    NEAREST("Gần nhất")
}

data class User(
    val id: String,
    val fullName: String,
    val email: String,
    val phone: String,
    val avatarUrl: String,
    val preferredCityId: Int,
    val role: UserRole = UserRole.CUSTOMER,
    val isActive: Boolean = true,
    val isLocked: Boolean = false
)

data class City(
    val id: Int,
    val name: String,
    val code: String,
    val countryCode: String,
    val isActive: Boolean
)

data class Category(
    val id: String,
    val name: String,
    val domainType: DomainType,
    val description: String
)

data class WorkingHour(
    val dayOfWeek: DayOfWeek,
    val openTime: LocalTime,
    val closeTime: LocalTime,
    val isClosed: Boolean = false
)

data class StaffWorkingHour(
    val staffId: String,
    val dayOfWeek: DayOfWeek,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val isDayOff: Boolean = false
)

data class Service(
    val id: String,
    val businessId: String,
    val name: String,
    val description: String,
    val durationMinutes: Int,
    val priceVnd: Long,
    val categoryName: String,
    val imageUrl: String,
    val isPopular: Boolean = false,
    val isActive: Boolean = true
)

data class Staff(
    val id: String,
    val businessId: String,
    val name: String,
    val role: String,
    val tier: StaffTier,
    val rating: Double,
    val reviewCount: Int,
    val experienceYears: Int,
    val avatarUrl: String,
    val bio: String,
    val qualifiedServiceIds: List<String>,
    val workingHours: List<StaffWorkingHour>,
    val isAvailable: Boolean = true
)

data class DiningTable(
    val id: String,
    val diningAreaId: String,
    val tableLabel: String,
    val capacity: Int,
    val isActive: Boolean = true
)

data class DiningArea(
    val id: String,
    val businessId: String,
    val type: DiningAreaType,
    val name: String,
    val description: String,
    // Display-only aggregate counts; allocation and availability MUST use active DiningTable items in tables (BR-FD-005..010)
    val maxTableCapacity: Int,
    val totalTables: Int,
    val tables: List<DiningTable> = emptyList(),
    val isAvailable: Boolean = true
)

data class Business(
    val id: String,
    val providerId: String,
    val name: String,
    val tagline: String,
    val domainType: DomainType,
    val categoryId: String,
    val categoryName: String,
    val cityId: Int,
    val provinceName: String = "",
    val address: String,
    val ward: String = "",
    val district: String,
    val latitude: Double,
    val longitude: Double,
    val rating: Double,
    val reviewCount: Int,
    val priceTier: String,
    val startingPriceVnd: Long,
    val coverImageUrl: String,
    val galleryImages: List<String>,
    val menuPreviewImages: List<String> = emptyList(),
    val description: String,
    val phone: String,
    val cuisines: List<String> = emptyList(),
    val features: List<String> = emptyList(),
    val workingHours: List<WorkingHour>,
    val services: List<Service> = emptyList(),
    val staff: List<Staff> = emptyList(),
    val diningAreas: List<DiningArea> = emptyList(),
    val status: BusinessStatus = BusinessStatus.APPROVED,
    val isActive: Boolean = true,
    val isPopular: Boolean = false,
    val isRecommended: Boolean = false,
    val isDemo: Boolean = false
)

data class BookingService(
    val serviceId: String,
    val serviceName: String,
    val durationMinutes: Int,
    val priceVnd: Long
)

data class Booking(
    val id: String,
    val bookingCode: String,
    val customerId: String,
    val businessId: String,
    val businessName: String,
    val businessImageUrl: String,
    val businessAddress: String,
    val businessWard: String = "",
    val businessDistrict: String = "",
    val businessCityId: Int = 1,
    val businessCityName: String = "",
    val businessCategory: String,
    val domainType: DomainType,
    val services: List<BookingService> = emptyList(),
    val staffId: String? = null,
    val staffName: String? = null,
    val staffRole: String? = null,
    val staffAvatarUrl: String? = null,
    val guestCount: Int? = null,
    val diningAreaId: String? = null,
    val diningAreaType: DiningAreaType? = null,
    val diningAreaName: String? = null,
    val diningTableId: String? = null,
    val date: LocalDate,
    val startTime: LocalTime,
    val endTime: LocalTime,
    val totalDurationMinutes: Int,
    val totalPriceVnd: Long,
    val status: BookingStatus,
    val specialRequests: String? = null,
    val createdAt: LocalDateTime
)

data class Review(
    val id: String,
    val bookingId: String,
    val businessId: String,
    val businessName: String,
    val userId: String,
    val userName: String,
    val userAvatarUrl: String,
    val rating: Double,
    val comment: String,
    val date: LocalDate,
    val tag: String? = null
)

data class Favorite(
    val id: String,
    val userId: String,
    val businessId: String,
    val createdAt: LocalDateTime
)

data class SearchFilter(
    val domainType: DomainType? = null,
    val categoryId: String? = null,
    val district: String? = null,
    val ward: String? = null,
    val priceTier: String? = null,
    val minRating: Double = 0.0,
    val maxDistanceKm: Double? = null,
    val sortOption: SortOption = SortOption.RECOMMENDED
)

data class TimeSlotAvailability(
    val time: LocalTime,
    val isAvailable: Boolean,
    val unavailableReason: String? = null,
    val startAtUtc: String? = null,
    val endAtUtc: String? = null
)

data class PagedResult<T>(
    val items: List<T>,
    val page: Int,
    val size: Int,
    val total: Long
) {
    val hasMore: Boolean
        get() = ((page + 1L) * size) < total
}

data class AvailabilityCheck(
    val available: Boolean,
    val startAtUtc: String,
    val endAtUtc: String,
    val durationMinutes: Int,
    val totalPriceVnd: Long?,
    val reasonCode: String?
)

data class BookingHistoryEvent(
    val id: String,
    val bookingId: String,
    val eventType: String,
    val actorUserId: String,
    val actorRole: String,
    val oldStatus: String? = null,
    val newStatus: String? = null,
    val oldStaffId: String? = null,
    val newStaffId: String? = null,
    val reason: String? = null,
    val createdAt: LocalDateTime
)

data class UserSettings(
    val notificationsEnabled: Boolean = true,
    val bookingRemindersEnabled: Boolean = true,
    val language: String = "Tiếng Việt",
    val darkThemeEnabled: Boolean = false,
    val shareAnalyticsEnabled: Boolean = true
)

data class FaqItem(
    val id: String,
    val category: String,
    val question: String,
    val answer: String
)

data class AppNotification(
    val id: String,
    val title: String,
    val message: String,
    val timestampLabel: String,
    val isUnread: Boolean
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
