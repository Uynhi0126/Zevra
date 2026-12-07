package com.zevra.android.domain.repository

import com.zevra.android.domain.model.AppNotification
import com.zevra.android.domain.model.AvailabilityCheck
import com.zevra.android.domain.model.Booking
import com.zevra.android.domain.model.BookingHistoryEvent
import com.zevra.android.domain.model.BookingStatus
import com.zevra.android.domain.model.Business
import com.zevra.android.domain.model.Category
import com.zevra.android.domain.model.City
import com.zevra.android.domain.model.DiningArea
import com.zevra.android.domain.model.DomainType
import com.zevra.android.domain.model.FaqItem
import com.zevra.android.domain.model.PagedResult
import com.zevra.android.domain.model.Review
import com.zevra.android.domain.model.Service
import com.zevra.android.domain.model.Staff
import com.zevra.android.domain.model.TimeSlotAvailability
import com.zevra.android.domain.model.User
import com.zevra.android.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalTime

interface AuthRepository {
    val currentUser: Flow<User?>
    suspend fun restoreSession(): Result<User?> = Result.success(currentUser.first())
    suspend fun login(email: String, password: String): Result<User>
    suspend fun register(
        fullName: String,
        email: String,
        phone: String,
        password: String
    ): Result<User>
    suspend fun requestPasswordReset(email: String): Result<Unit>
    suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit>
    suspend fun logout()
    suspend fun updateProfile(fullName: String, email: String, phone: String, avatarUrl: String?): Result<User>
}

interface CityRepository {
    val preferredCityId: Flow<Int>
    fun observeCities(): Flow<List<City>>
    suspend fun getCities(): List<City>
    suspend fun getCityById(cityId: Int): City?
    suspend fun setPreferredCity(cityId: Int)
    suspend fun setCityActive(cityId: Int, isActive: Boolean)
}

interface BusinessRepository {
    suspend fun getBusinessesPage(
        provinceName: String? = null,
        domainType: DomainType? = null,
        categoryId: String? = null,
        query: String? = null,
        page: Int = 0,
        size: Int = 20
    ): Result<PagedResult<Business>>

    suspend fun getCategories(domainType: DomainType? = null): Result<List<Category>>
    suspend fun getBusinessDetail(businessId: String): Result<Business>

    // Legacy compatibility helpers (delegating to real API)
    fun observeAllBusinesses(): Flow<List<Business>>
    fun observeBusinessesByCity(cityId: Int): Flow<List<Business>>
    fun observeCategories(): Flow<List<Category>>
    suspend fun getBusinessById(businessId: String): Business?
    suspend fun getServicesForBusiness(businessId: String): List<Service>
    suspend fun getStaffForBusiness(businessId: String): List<Staff>
    suspend fun searchBusinesses(
        cityId: Int,
        query: String,
        domainType: DomainType? = null,
        categoryId: String? = null
    ): List<Business>
    suspend fun createOrUpdateBusiness(business: Business): Result<Business>
}

interface BookingRepository {
    val bookingUpdates: Flow<Unit>
    fun observeBookingsForCurrentUser(): Flow<List<Booking>>

    suspend fun getMyBookings(
        status: BookingStatus? = null,
        page: Int = 0,
        size: Int = 50
    ): Result<PagedResult<Booking>>

    suspend fun getBeautySlots(
        businessId: String,
        staffId: String,
        serviceIds: List<String>,
        date: LocalDate
    ): Result<List<TimeSlotAvailability>>

    suspend fun checkBeautyAvailability(
        businessId: String,
        staffId: String,
        serviceIds: List<String>,
        startAtUtc: String
    ): Result<AvailabilityCheck>

    suspend fun getFoodDrinkSlots(
        businessId: String,
        diningAreaId: String,
        partySize: Int,
        date: LocalDate
    ): Result<List<TimeSlotAvailability>>

    suspend fun getBookingsForStaffOnDate(staffId: String, date: LocalDate): List<Booking>
    suspend fun getDiningBookingsForAreaOnDate(
        businessId: String,
        diningAreaId: String,
        date: LocalDate
    ): List<Booking>

    suspend fun getBookingById(bookingId: String): Result<Booking>
    suspend fun getBookingHistory(bookingId: String): Result<List<BookingHistoryEvent>>

    suspend fun createBeautyBooking(
        business: Business,
        services: List<Service>,
        staff: Staff,
        date: LocalDate,
        startTime: LocalTime,
        specialRequests: String? = null,
        startAtUtc: String? = null
    ): Result<Booking>

    suspend fun createDiningReservation(
        business: Business,
        guestCount: Int,
        diningArea: DiningArea,
        date: LocalDate,
        startTime: LocalTime,
        specialRequests: String? = null,
        startAtUtc: String? = null
    ): Result<Booking>

    suspend fun cancelBooking(bookingId: String, reason: String? = null): Result<Booking>
}

interface FavoriteRepository {
    fun observeFavoriteBusinessIds(userId: String): Flow<Set<String>>
    suspend fun getFavoriteBusinesses(page: Int = 0, size: Int = 50): Result<PagedResult<Business>>
    suspend fun refreshFavorites(): Result<Set<String>>
    suspend fun isFavorite(businessId: String): Result<Boolean>
    suspend fun addFavorite(businessId: String): Result<Boolean>
    suspend fun removeFavorite(userId: String, businessId: String): Result<Boolean>
    suspend fun toggleFavorite(userId: String, businessId: String): Result<Boolean>
}

interface ReviewRepository {
    suspend fun getBusinessReviews(
        businessId: String,
        page: Int = 0,
        size: Int = 50
    ): Result<PagedResult<Review>>

    fun observeReviewsForBusiness(businessId: String): Flow<List<Review>>
    fun observeReviewsByCurrentUser(): Flow<List<Review>>
    suspend fun submitReview(
        bookingId: String,
        businessId: String,
        businessName: String,
        rating: Double,
        comment: String
    ): Result<Review>
}

interface SettingsRepository {
    val settings: Flow<UserSettings>
    val notifications: Flow<List<AppNotification>>
    suspend fun updateSettings(transform: (UserSettings) -> UserSettings)
    suspend fun markAllNotificationsRead()
    fun getFaqItems(): List<FaqItem>
}
