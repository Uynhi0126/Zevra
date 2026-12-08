package com.zevra.android.data.remote

import com.google.gson.annotations.SerializedName

data class HealthResponseDto(
    @SerializedName("status") val status: String,
    @SerializedName("database") val database: String,
    @SerializedName("timestamp") val timestamp: String
)

data class PageResponseDto<T>(
    @SerializedName("items") val items: List<T> = emptyList(),
    @SerializedName("page") val page: Int = 0,
    @SerializedName("size") val size: Int = 20,
    @SerializedName("total") val total: Long = 0L
)

// ---------- Auth ----------

data class RegisterRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String,
    @SerializedName("fullName") val fullName: String,
    @SerializedName("phoneNumber") val phoneNumber: String?
)

data class LoginRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String
)

data class AuthUserDto(
    @SerializedName("id") val id: String,
    @SerializedName("email") val email: String,
    @SerializedName("fullName") val fullName: String,
    @SerializedName(value = "phoneNumber", alternate = ["phone"])
    val phoneNumber: String? = null,
    @SerializedName("avatarUrl") val avatarUrl: String? = null,
    @SerializedName("role") val role: String = "CUSTOMER",
    @SerializedName("status") val status: String? = null
)

data class LoginResponseDto(
    @SerializedName(value = "user", alternate = ["profile"])
    val user: AuthUserDto,
    @SerializedName(value = "accessToken", alternate = ["token"])
    val accessToken: String,
    @SerializedName("tokenType") val tokenType: String = "Bearer",
    @SerializedName(value = "expiresInSeconds", alternate = ["expiresIn"])
    val expiresInSeconds: Long = 3600
)

// ---------- Marketplace & Catalog ----------

data class CategoryDto(
    @SerializedName("id") val id: Long,
    @SerializedName("domain") val domain: String,
    @SerializedName("name") val name: String
)

data class BusinessDto(
    @SerializedName("id") val id: Long,
    @SerializedName("providerId") val providerId: Long,
    @SerializedName("categoryId") val categoryId: Long,
    @SerializedName("domain") val domain: String,
    @SerializedName("categoryName") val categoryName: String,
    @SerializedName("name") val name: String,
    @SerializedName("description") val description: String? = null,
    @SerializedName("phoneNumber") val phoneNumber: String? = null,
    @SerializedName("provinceName") val provinceName: String? = null,
    @SerializedName("wardName") val wardName: String? = null,
    @SerializedName("addressDetail") val addressDetail: String? = null,
    @SerializedName("latitude") val latitude: Double? = null,
    @SerializedName("longitude") val longitude: Double? = null,
    @SerializedName("avatarUrl") val avatarUrl: String? = null,
    @SerializedName("status") val status: String = "APPROVED",
    @SerializedName("isActive") val isActive: Boolean = true,
    @SerializedName("ratingAvg") val ratingAvg: Double = 0.0,
    @SerializedName("ratingCount") val ratingCount: Long = 0L
)

data class ImageDto(
    @SerializedName("id") val id: Long,
    @SerializedName("businessId") val businessId: Long,
    @SerializedName("imageUrl") val imageUrl: String,
    @SerializedName("sortOrder") val sortOrder: Int = 0
)

data class HourEntryDto(
    @SerializedName("dayOfWeek") val dayOfWeek: Int,
    @SerializedName("openTime") val openTime: String,
    @SerializedName("closeTime") val closeTime: String
)

data class ServiceDto(
    @SerializedName("id") val id: Long,
    @SerializedName("businessId") val businessId: Long,
    @SerializedName("name") val name: String,
    @SerializedName("description") val description: String? = null,
    @SerializedName("priceVnd") val priceVnd: Long,
    @SerializedName("durationMinutes") val durationMinutes: Int,
    @SerializedName("imageUrl") val imageUrl: String? = null,
    @SerializedName("isActive") val isActive: Boolean = true
)

data class StaffDto(
    @SerializedName("id") val id: Long,
    @SerializedName("userId") val userId: Long = 0L,
    @SerializedName("businessId") val businessId: Long,
    @SerializedName("fullName") val fullName: String,
    @SerializedName("email") val email: String = "",
    @SerializedName("phoneNumber") val phoneNumber: String? = null,
    @SerializedName("avatarUrl") val avatarUrl: String? = null,
    @SerializedName("accountStatus") val accountStatus: String = "",
    @SerializedName("isActive") val isActive: Boolean = true,
    @SerializedName("serviceIds") val serviceIds: List<Long> = emptyList()
)

data class DiningAreaDto(
    @SerializedName("id") val id: Long,
    @SerializedName("businessId") val businessId: Long,
    @SerializedName("name") val name: String,
    @SerializedName("isActive") val isActive: Boolean = true
)

// ---------- Availability & Bookings ----------

data class AvailabilityDto(
    @SerializedName("available") val available: Boolean,
    @SerializedName("startAt") val startAt: String,
    @SerializedName("endAt") val endAt: String,
    @SerializedName("durationMinutes") val durationMinutes: Int,
    @SerializedName("totalPriceVnd") val totalPriceVnd: Long? = null,
    @SerializedName("reasonCode") val reasonCode: String? = null
)

data class SlotDto(
    @SerializedName("startAt") val startAt: String,
    @SerializedName("endAt") val endAt: String,
    @SerializedName("available") val available: Boolean
)

data class BeautyBookingRequestDto(
    @SerializedName("businessId") val businessId: Long,
    @SerializedName("serviceIds") val serviceIds: List<Long>,
    @SerializedName("staffId") val staffId: Long,
    @SerializedName("startAt") val startAt: String
)

data class FoodDrinkBookingRequestDto(
    @SerializedName("businessId") val businessId: Long,
    @SerializedName("diningAreaId") val diningAreaId: Long,
    @SerializedName("partySize") val partySize: Int,
    @SerializedName("startAt") val startAt: String
)

data class CancelBookingRequestDto(
    @SerializedName("reason") val reason: String? = null
)

data class BookingServiceSnapshotDto(
    @SerializedName("serviceId") val serviceId: Long,
    @SerializedName("serviceName") val serviceName: String,
    @SerializedName("priceVnd") val priceVnd: Long,
    @SerializedName("durationMinutes") val durationMinutes: Int
)

data class BookingDto(
    @SerializedName("id") val id: Long,
    @SerializedName("customerId") val customerId: Long,
    @SerializedName("businessId") val businessId: Long,
    @SerializedName("businessName") val businessName: String,
    @SerializedName("bookingType") val bookingType: String,
    @SerializedName("status") val status: String,
    @SerializedName("startAt") val startAt: String,
    @SerializedName("endAt") val endAt: String,
    @SerializedName("durationMinutes") val durationMinutes: Int,
    @SerializedName("totalPriceVnd") val totalPriceVnd: Long? = null,
    @SerializedName("staffId") val staffId: Long? = null,
    @SerializedName("staffName") val staffName: String? = null,
    @SerializedName("diningAreaId") val diningAreaId: Long? = null,
    @SerializedName("diningTableId") val diningTableId: Long? = null,
    @SerializedName("partySize") val partySize: Int? = null,
    @SerializedName("services") val services: List<BookingServiceSnapshotDto> = emptyList(),
    @SerializedName("createdAt") val createdAt: String,
    @SerializedName("updatedAt") val updatedAt: String
)

data class BookingHistoryDto(
    @SerializedName("id") val id: Long,
    @SerializedName("bookingId") val bookingId: Long,
    @SerializedName("eventType") val eventType: String,
    @SerializedName("actorUserId") val actorUserId: Long,
    @SerializedName("actorRole") val actorRole: String,
    @SerializedName("oldStatus") val oldStatus: String? = null,
    @SerializedName("newStatus") val newStatus: String? = null,
    @SerializedName("oldStaffId") val oldStaffId: Long? = null,
    @SerializedName("newStaffId") val newStaffId: Long? = null,
    @SerializedName("reason") val reason: String? = null,
    @SerializedName("createdAt") val createdAt: String
)

// ---------- Reviews & Favorites ----------

data class ReviewRequestDto(
    @SerializedName("rating") val rating: Int,
    @SerializedName("comment") val comment: String? = null
)

data class ReviewDto(
    @SerializedName("id") val id: Long,
    @SerializedName("bookingId") val bookingId: Long,
    @SerializedName("businessId") val businessId: Long,
    @SerializedName("customerName") val customerName: String,
    @SerializedName("rating") val rating: Int,
    @SerializedName("comment") val comment: String? = null,
    @SerializedName("createdAt") val createdAt: String
)

data class FavoriteRequestDto(
    @SerializedName("businessId") val businessId: Long
)

data class FavoriteDto(
    @SerializedName("businessId") val businessId: Long,
    @SerializedName("isFavorite") val isFavorite: Boolean
)

// ---------- Error Envelope ----------

data class ApiErrorDto(
    @SerializedName("code") val code: String? = null,
    @SerializedName("message") val message: String? = null,
    @SerializedName("fieldErrors") val fieldErrors: Map<String, String>? = null
)

/** Server error envelope: {"success":false,"error":{"code","message","fieldErrors"}}. */
data class ApiErrorResponseDto(
    @SerializedName("success") val success: Boolean = false,
    @SerializedName("error") val error: ApiErrorDto? = null
)
