package com.zevra.android.data.remote

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Real Retrofit API contract aligned with ZEVRA Spring Boot backend (/api/v1).
 */
interface ZevraApiService {

    // ---------- Health ----------

    @GET("api/v1/health")
    suspend fun getHealth(): HealthResponseDto

    // ---------- Auth ----------

    @POST("api/v1/auth/register")
    suspend fun register(
        @Body body: RegisterRequest
    ): AuthUserDto

    @POST("api/v1/auth/login")
    suspend fun login(
        @Body body: LoginRequest
    ): LoginResponseDto

    @GET("api/v1/auth/me")
    suspend fun getAuthMe(): AuthUserDto

    // ---------- Categories & Marketplace ----------

    @GET("api/v1/categories")
    suspend fun getCategories(
        @Query("domain") domain: String? = null
    ): List<CategoryDto>

    @GET("api/v1/businesses")
    suspend fun getBusinesses(
        @Query("categoryId") categoryId: Long? = null,
        @Query("domain") domain: String? = null,
        @Query("q") query: String? = null,
        @Query("provinceName") provinceName: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): PageResponseDto<BusinessDto>

    @GET("api/v1/businesses/{id}")
    suspend fun getBusinessDetail(
        @Path("id") businessId: Long
    ): BusinessDto

    @GET("api/v1/businesses/{id}/images")
    suspend fun getBusinessImages(
        @Path("id") businessId: Long
    ): List<ImageDto>

    @GET("api/v1/businesses/{id}/hours")
    suspend fun getBusinessHours(
        @Path("id") businessId: Long
    ): List<HourEntryDto>

    @GET("api/v1/businesses/{id}/services")
    suspend fun getBusinessServices(
        @Path("id") businessId: Long
    ): List<ServiceDto>

    @GET("api/v1/businesses/{id}/staff")
    suspend fun getBusinessStaff(
        @Path("id") businessId: Long
    ): List<StaffDto>

    @GET("api/v1/businesses/{id}/dining-areas")
    suspend fun getBusinessDiningAreas(
        @Path("id") businessId: Long
    ): List<DiningAreaDto>

    @GET("api/v1/businesses/{id}/menu-previews")
    suspend fun getBusinessMenuPreviews(
        @Path("id") businessId: Long
    ): List<ImageDto>

    @GET("api/v1/businesses/{id}/reviews")
    suspend fun getBusinessReviews(
        @Path("id") businessId: Long,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): PageResponseDto<ReviewDto>

    // ---------- Availability ----------

    @GET("api/v1/availability/beauty")
    suspend fun checkBeautyAvailability(
        @Query("businessId") businessId: Long,
        @Query("staffId") staffId: Long,
        @Query("serviceIds") serviceIds: String,
        @Query("startAt") startAt: String
    ): AvailabilityDto

    @GET("api/v1/availability/beauty/slots")
    suspend fun getBeautySlots(
        @Query("businessId") businessId: Long,
        @Query("staffId") staffId: Long,
        @Query("serviceIds") serviceIds: String,
        @Query("date") date: String
    ): List<SlotDto>

    @GET("api/v1/availability/food-drink")
    suspend fun checkFoodDrinkAvailability(
        @Query("businessId") businessId: Long,
        @Query("diningAreaId") diningAreaId: Long,
        @Query("partySize") partySize: Int,
        @Query("startAt") startAt: String
    ): AvailabilityDto

    @GET("api/v1/availability/food-drink/slots")
    suspend fun getFoodDrinkSlots(
        @Query("businessId") businessId: Long,
        @Query("diningAreaId") diningAreaId: Long,
        @Query("partySize") partySize: Int,
        @Query("date") date: String
    ): List<SlotDto>

    // ---------- Bookings ----------

    @POST("api/v1/bookings/beauty")
    suspend fun createBeautyBooking(
        @Body body: BeautyBookingRequestDto
    ): BookingDto

    @POST("api/v1/bookings/food-drink")
    suspend fun createFoodDrinkBooking(
        @Body body: FoodDrinkBookingRequestDto
    ): BookingDto

    @GET("api/v1/bookings")
    suspend fun getBookings(
        @Query("status") status: String? = null,
        @Query("businessId") businessId: Long? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): PageResponseDto<BookingDto>

    @GET("api/v1/bookings/{id}")
    suspend fun getBookingDetail(
        @Path("id") bookingId: Long
    ): BookingDto

    @GET("api/v1/bookings/{id}/history")
    suspend fun getBookingHistory(
        @Path("id") bookingId: Long
    ): List<BookingHistoryDto>

    @POST("api/v1/bookings/{id}/cancel")
    suspend fun cancelBooking(
        @Path("id") bookingId: Long,
        @Body body: CancelBookingRequestDto = CancelBookingRequestDto()
    ): BookingDto

    // ---------- Reviews & Favorites ----------

    @POST("api/v1/bookings/{bookingId}/review")
    suspend fun createReview(
        @Path("bookingId") bookingId: Long,
        @Body body: ReviewRequestDto
    ): ReviewDto

    @GET("api/v1/favorites")
    suspend fun getFavorites(
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 20
    ): PageResponseDto<BusinessDto>

    @GET("api/v1/favorites/{businessId}")
    suspend fun getFavoriteStatus(
        @Path("businessId") businessId: Long
    ): FavoriteDto

    @POST("api/v1/favorites")
    suspend fun addFavorite(
        @Body body: FavoriteRequestDto
    ): FavoriteDto

    @DELETE("api/v1/favorites/{businessId}")
    suspend fun removeFavorite(
        @Path("businessId") businessId: Long
    ): FavoriteDto
}
