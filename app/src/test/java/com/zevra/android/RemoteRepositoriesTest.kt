package com.zevra.android

import com.google.gson.Gson
import com.zevra.android.data.auth.AuthSessionEvents
import com.zevra.android.data.remote.ApiErrorMapper
import com.zevra.android.data.remote.ApiException
import com.zevra.android.data.remote.AvailabilityDto
import com.zevra.android.data.remote.BookingDto
import com.zevra.android.data.remote.BookingServiceSnapshotDto
import com.zevra.android.data.remote.BusinessDto
import com.zevra.android.data.remote.CategoryDto
import com.zevra.android.data.remote.DiningAreaDto
import com.zevra.android.data.remote.FavoriteDto
import com.zevra.android.data.remote.HourEntryDto
import com.zevra.android.data.remote.ImageDto
import com.zevra.android.data.remote.PageResponseDto
import com.zevra.android.data.remote.ReviewDto
import com.zevra.android.data.remote.ServiceDto
import com.zevra.android.data.remote.SlotDto
import com.zevra.android.data.remote.StaffDto
import com.zevra.android.data.remote.ZevraApiService
import com.zevra.android.data.remote.ZevraTime
import com.zevra.android.data.remote.toDomain
import com.zevra.android.data.repository.RemoteBookingRepository
import com.zevra.android.data.repository.RemoteBusinessRepository
import com.zevra.android.data.repository.RemoteFavoriteRepository
import com.zevra.android.data.repository.RemoteReviewRepository
import com.zevra.android.domain.model.BookingStatus
import com.zevra.android.domain.model.City
import com.zevra.android.domain.model.DiningArea
import com.zevra.android.domain.model.DiningAreaType
import com.zevra.android.domain.model.DomainType
import com.zevra.android.domain.model.Service
import com.zevra.android.domain.model.Staff
import com.zevra.android.domain.model.StaffTier
import com.zevra.android.domain.repository.CityRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.lang.reflect.Proxy
import java.time.LocalDate
import java.time.LocalTime

class RemoteRepositoriesTest {

    private val gson = Gson()
    private val errorMapper = ApiErrorMapper(gson)

    private val fakeCityRepository = object : CityRepository {
        private val pref = MutableStateFlow(0)
        private val cities = MutableStateFlow(
            listOf(
                City(0, "Tất cả khu vực", "ALL", "VN", true),
                City(1, "TP. Hồ Chí Minh", "HCM", "VN", true),
                City(2, "Hà Nội", "HAN", "VN", true)
            )
        )
        override val preferredCityId: Flow<Int> = pref
        override fun observeCities(): Flow<List<City>> = cities
        override suspend fun getCities(): List<City> = cities.value
        override suspend fun getCityById(cityId: Int): City? = cities.value.firstOrNull { it.id == cityId }
        override suspend fun setPreferredCity(cityId: Int) { pref.value = cityId }
        override suspend fun setCityActive(cityId: Int, isActive: Boolean) = Unit
    }

    @Test
    fun `osm demo business dto is detected and placeholder phone and avatar are sanitized`() {
        val dto = BusinessDto(
            id = 101L,
            providerId = 2L,
            categoryId = 1L,
            domain = "BEAUTY",
            categoryName = "Hair Salon",
            name = "Beauty Salon Ngàn Tóc Đẹp",
            description = "Địa điểm demo từ OpenStreetMap, chưa phải đối tác ZEVRA. Dữ liệu địa điểm © OpenStreetMap contributors.",
            phoneNumber = "Chưa có thông tin liên hệ (demo)",
            provinceName = "TP. Hồ Chí Minh",
            wardName = "Phường 2",
            addressDetail = "126 Phan Đình Phùng, Phú Nhuận",
            latitude = 10.7947708,
            longitude = 106.6835294,
            avatarUrl = "/assets/zevra-demo-placeholder.png",
            status = "APPROVED",
            isActive = true,
            ratingAvg = 0.0,
            ratingCount = 0L
        )

        val business = dto.toDomain()

        assertTrue(business.isDemo)
        assertEquals("", business.phone)
        assertEquals("", business.coverImageUrl)
        assertTrue(business.galleryImages.isEmpty())
        assertEquals("TP. Hồ Chí Minh", business.provinceName)
    }

    @Test
    fun `remote business repository returns paged approved businesses and excludes inactive or pending`() = runTest {
        val api = fakeApi(
            mapOf(
                "getBusinesses" to {
                    PageResponseDto(
                        items = listOf(
                            sampleBusinessDto(id = 1L, status = "APPROVED", isActive = true),
                            sampleBusinessDto(id = 2L, status = "PENDING_APPROVAL", isActive = true),
                            sampleBusinessDto(id = 3L, status = "APPROVED", isActive = false)
                        ),
                        page = 0,
                        size = 20,
                        total = 3L
                    )
                }
            )
        )
        val repo = RemoteBusinessRepository(api, fakeCityRepository, errorMapper)

        val result = repo.getBusinessesPage(page = 0, size = 20)

        assertTrue(result.isSuccess)
        val page = result.getOrThrow()
        assertEquals(1, page.items.size)
        assertEquals("1", page.items.first().id)
    }

    @Test
    fun `remote business repository propagates network failure instead of returning fallback mock data`() = runTest {
        val delegate = fakeApi(emptyMap())
        val api = object : ZevraApiService by delegate {
            override suspend fun getBusinesses(
                categoryId: Long?,
                domain: String?,
                query: String?,
                provinceName: String?,
                page: Int,
                size: Int
            ): PageResponseDto<BusinessDto> {
                throw IOException("Connection refused")
            }
        }
        val repo = RemoteBusinessRepository(api, fakeCityRepository, errorMapper)

        val result = repo.getBusinessesPage()

        assertTrue(result.isFailure)
        val err = result.exceptionOrNull() as ApiException
        assertEquals("NETWORK_ERROR", err.errorCode)
        assertTrue(err.message.contains("Không thể kết nối"))
    }

    @Test
    fun `remote business repository loads beauty detail with images hours services and staff`() = runTest {
        val api = fakeApi(
            mapOf(
                "getBusinessDetail" to { sampleBusinessDto(id = 10L, domain = "BEAUTY") },
                "getBusinessImages" to { listOf(ImageDto(1L, 10L, "https://example.com/1.jpg", 0)) },
                "getBusinessHours" to { listOf(HourEntryDto(1, "09:00", "20:00")) },
                "getBusinessServices" to { listOf(ServiceDto(11L, 10L, "Cắt tóc", "Mô tả", 250000L, 60, null, true)) },
                "getBusinessStaff" to { listOf(StaffDto(21L, 0L, 10L, "Nguyễn Lan", "", null, null, "", true, listOf(11L))) }
            )
        )
        val repo = RemoteBusinessRepository(api, fakeCityRepository, errorMapper)

        val result = repo.getBusinessDetail("10")

        assertTrue(result.isSuccess)
        val biz = result.getOrThrow()
        assertEquals(DomainType.BEAUTY_WELLNESS, biz.domainType)
        assertEquals(1, biz.services.size)
        assertEquals(1, biz.staff.size)
        assertEquals(listOf("11"), biz.staff.first().qualifiedServiceIds)
        assertEquals(1, biz.workingHours.size)
    }

    @Test
    fun `remote business repository loads food drink detail with dining areas and menu previews`() = runTest {
        val api = fakeApi(
            mapOf(
                "getBusinessDetail" to { sampleBusinessDto(id = 20L, domain = "FOOD_DRINK") },
                "getBusinessImages" to { emptyList<ImageDto>() },
                "getBusinessHours" to { listOf(HourEntryDto(1, "10:00", "22:00")) },
                "getBusinessDiningAreas" to { listOf(DiningAreaDto(31L, 20L, "Sân vườn ngoài trời", true)) },
                "getBusinessMenuPreviews" to { listOf(ImageDto(2L, 20L, "https://example.com/menu.jpg", 0)) }
            )
        )
        val repo = RemoteBusinessRepository(api, fakeCityRepository, errorMapper)

        val result = repo.getBusinessDetail("20")

        assertTrue(result.isSuccess)
        val biz = result.getOrThrow()
        assertEquals(DomainType.FOOD_DRINK, biz.domainType)
        assertEquals(1, biz.diningAreas.size)
        assertEquals(DiningAreaType.OUTDOOR, biz.diningAreas.first().type)
        assertEquals(listOf("https://example.com/menu.jpg"), biz.menuPreviewImages)
    }

    @Test
    fun `remote booking repository converts UTC slots to Asia Ho Chi Minh time and creates beauty booking`() = runTest {
        val api = fakeApi(
            mapOf(
                "getBeautySlots" to {
                    listOf(
                        SlotDto("2026-12-10T02:00:00Z", "2026-12-10T03:00:00Z", true),
                        SlotDto("2026-12-10T02:30:00Z", "2026-12-10T03:30:00Z", false)
                    )
                },
                "checkBeautyAvailability" to {
                    AvailabilityDto(true, "2026-12-10T02:00:00Z", "2026-12-10T03:00:00Z", 60, 250000L, null)
                },
                "createBeautyBooking" to {
                    sampleBookingDto(id = 55L, type = "BEAUTY", status = "CONFIRMED")
                }
            )
        )
        val repo = RemoteBookingRepository(api, errorMapper)

        val slots = repo.getBeautySlots("10", "21", listOf("11"), LocalDate.of(2026, 12, 10)).getOrThrow()
        assertEquals(2, slots.size)
        assertEquals(LocalTime.of(9, 0), slots[0].time) // 02:00Z == 09:00 Asia/Ho_Chi_Minh
        assertTrue(slots[0].isAvailable)
        assertFalse(slots[1].isAvailable)

        val check = repo.checkBeautyAvailability("10", "21", listOf("11"), "2026-12-10T02:00:00Z").getOrThrow()
        assertTrue(check.available)
        assertEquals(250000L, check.totalPriceVnd)

        val created = repo.createBeautyBooking(
            business = sampleBusinessDto(10L, "BEAUTY").toDomain(),
            services = listOf(Service("11", "10", "Cắt tóc", "", 60, 250000L, "Hair", "", false, true)),
            staff = Staff("21", "10", "Lan", "Chuyên viên", StaffTier.SENIOR, 0.0, 0, 0, "", "", listOf("11"), emptyList(), true),
            date = LocalDate.of(2026, 12, 10),
            startTime = LocalTime.of(9, 0),
            startAtUtc = "2026-12-10T02:00:00Z"
        ).getOrThrow()

        assertEquals("55", created.id)
        assertEquals(BookingStatus.CONFIRMED, created.status)
        assertEquals(LocalTime.of(9, 0), created.startTime)
    }

    @Test
    fun `remote booking repository maps conflict and cancellation window errors to Vietnamese`() = runTest {
        val conflictError = httpError(
            409,
            """{"success":false,"error":{"code":"STAFF_UNAVAILABLE","message":"Staff already has a booking"}}"""
        )
        val windowError = httpError(
            409,
            """{"success":false,"error":{"code":"CANCELLATION_WINDOW","message":"Must cancel 2h before"}}"""
        )
        val api = fakeApi(
            mapOf(
                "createBeautyBooking" to { throw conflictError },
                "cancelBooking" to { throw windowError }
            )
        )
        val repo = RemoteBookingRepository(api, errorMapper)

        val createRes = repo.createBeautyBooking(
            business = sampleBusinessDto(10L, "BEAUTY").toDomain(),
            services = listOf(Service("11", "10", "Cắt tóc", "", 60, 250000L, "Hair", "", false, true)),
            staff = Staff("21", "10", "Lan", "Chuyên viên", StaffTier.SENIOR, 0.0, 0, 0, "", "", listOf("11"), emptyList(), true),
            date = LocalDate.of(2026, 12, 10),
            startTime = LocalTime.of(9, 0)
        )
        assertTrue(createRes.isFailure)
        val createEx = createRes.exceptionOrNull() as ApiException
        assertEquals("STAFF_UNAVAILABLE", createEx.errorCode)
        assertTrue(createEx.message.contains("Nhân viên"))

        val cancelRes = repo.cancelBooking("55")
        assertTrue(cancelRes.isFailure)
        val cancelEx = cancelRes.exceptionOrNull() as ApiException
        assertEquals("CANCELLATION_WINDOW", cancelEx.errorCode)
        assertTrue(cancelEx.message.contains("2 tiếng"))
    }

    @Test
    fun `remote booking repository creates food drink reservation and handles table unavailable`() = runTest {
        val tableFull = httpError(
            409,
            """{"success":false,"error":{"code":"TABLE_UNAVAILABLE","message":"No suitable table"}}"""
        )
        val api = fakeApi(
            mapOf(
                "createFoodDrinkBooking" to { throw tableFull }
            )
        )
        val repo = RemoteBookingRepository(api, errorMapper)

        val res = repo.createDiningReservation(
            business = sampleBusinessDto(20L, "FOOD_DRINK").toDomain(),
            guestCount = 6,
            diningArea = DiningArea("31", "20", DiningAreaType.INDOOR, "Trong nhà", "", 0, 0, emptyList(), true),
            date = LocalDate.of(2026, 12, 10),
            startTime = LocalTime.of(19, 0)
        )
        assertTrue(res.isFailure)
        val ex = res.exceptionOrNull() as ApiException
        assertEquals("TABLE_UNAVAILABLE", ex.errorCode)
        assertTrue(ex.message.contains("Không còn bàn trống"))
    }

    @Test
    fun `remote favorite repository adds removes and tracks ids cleanly`() = runTest {
        val api = fakeApi(
            mapOf(
                "addFavorite" to { FavoriteDto(10L, true) },
                "removeFavorite" to { FavoriteDto(10L, false) },
                "getFavorites" to { PageResponseDto(listOf(sampleBusinessDto(10L)), 0, 20, 1L) }
            )
        )
        val repo = RemoteFavoriteRepository(api, AuthSessionEvents(), errorMapper)

        val added = repo.addFavorite("10").getOrThrow()
        assertTrue(added)
        assertTrue(repo.observeFavoriteBusinessIds("1").first().contains("10"))

        val list = repo.getFavoriteBusinesses().getOrThrow()
        assertEquals(1, list.items.size)

        val removed = repo.removeFavorite("1", "10").getOrThrow()
        assertFalse(removed)
        assertFalse(repo.observeFavoriteBusinessIds("1").first().contains("10"))
    }

    @Test
    fun `remote review repository submits review and parses validation fieldErrors and 403`() = runTest {
        val forbiddenError = httpError(
            403,
            """{"success":false,"error":{"code":"ACCESS_DENIED","message":"Forbidden"}}"""
        )
        val validationError = httpError(
            400,
            """{"success":false,"error":{"code":"VALIDATION_ERROR","message":"Request validation failed.","fieldErrors":{"rating":"must be less than or equal to 5"}}}"""
        )
        val api = fakeApi(
            mapOf(
                "createReview" to {
                    ReviewDto(99L, 55L, 10L, "Khách Hàng", 5, "Rất hài lòng", "2026-12-10T04:00:00Z")
                }
            )
        )
        val repo = RemoteReviewRepository(api, errorMapper)
        val created = repo.submitReview("55", "10", "Salon A", 5.0, "Rất hài lòng").getOrThrow()
        assertEquals("99", created.id)
        assertEquals(5.0, created.rating, 0.001)

        val mapped403 = errorMapper.map(forbiddenError, "fallback")
        assertEquals(403, mapped403.httpCode)
        assertTrue(mapped403.message.contains("không có quyền"))

        val mapped400 = errorMapper.map(validationError, "fallback")
        assertEquals("VALIDATION_ERROR", mapped400.errorCode)
        assertNotNull(mapped400.fieldErrors["rating"])
        assertTrue(mapped400.message.contains("1 đến 5"))
    }

    @Test
    fun `zevratime converts Asia Ho Chi Minh local time to UTC ISO accurately`() {
        val utc = ZevraTime.toUtcIso(LocalDate.of(2026, 12, 10), LocalTime.of(9, 30))
        assertEquals("2026-12-10T02:30:00Z", utc)
    }

    @Test
    fun `remote booking repository maps booking history cancellation reason and Asia Ho Chi Minh time`() = runTest {
        val api = fakeApi(
            mapOf(
                "getBookingHistory" to {
                    listOf(
                        com.zevra.android.data.remote.BookingHistoryDto(
                            id = 1L,
                            bookingId = 55L,
                            eventType = "STATUS_CHANGE",
                            actorUserId = 2L,
                            actorRole = "PROVIDER",
                            oldStatus = "CONFIRMED",
                            newStatus = "CANCELLED",
                            reason = "Bảo trì thiết bị đột xuất",
                            createdAt = "2026-12-07T02:15:00Z"
                        )
                    )
                }
            )
        )
        val repo = RemoteBookingRepository(api, errorMapper)
        val events = repo.getBookingHistory("55").getOrThrow()
        assertEquals(1, events.size)
        assertEquals("PROVIDER", events[0].actorRole)
        assertEquals("Bảo trì thiết bị đột xuất", events[0].reason)
        assertEquals(LocalTime.of(9, 15), events[0].createdAt.toLocalTime())
    }

    private fun sampleBusinessDto(
        id: Long,
        domain: String = "BEAUTY",
        status: String = "APPROVED",
        isActive: Boolean = true
    ) = BusinessDto(
        id = id,
        providerId = 5L,
        categoryId = 1L,
        domain = domain,
        categoryName = if (domain == "BEAUTY") "Hair Salon" else "Restaurant",
        name = "Cơ sở #$id",
        description = "Mô tả cơ sở thật",
        phoneNumber = "0901234567",
        provinceName = "TP. Hồ Chí Minh",
        wardName = "Phường Bến Nghé",
        addressDetail = "123 Lê Lợi, Quận 1",
        latitude = 10.77,
        longitude = 106.70,
        avatarUrl = "https://example.com/avatar.jpg",
        status = status,
        isActive = isActive,
        ratingAvg = 4.8,
        ratingCount = 12L
    )

    private fun sampleBookingDto(id: Long, type: String, status: String) = BookingDto(
        id = id,
        customerId = 7L,
        businessId = 10L,
        businessName = "Cơ sở #10",
        bookingType = type,
        status = status,
        startAt = "2026-12-10T02:00:00Z",
        endAt = "2026-12-10T03:00:00Z",
        durationMinutes = 60,
        totalPriceVnd = 250000L,
        staffId = 21L,
        staffName = "Nguyễn Lan",
        diningAreaId = null,
        diningTableId = null,
        partySize = null,
        services = listOf(BookingServiceSnapshotDto(11L, "Cắt tóc", 250000L, 60)),
        createdAt = "2026-12-06T10:00:00Z",
        updatedAt = "2026-12-06T10:00:00Z"
    )

    private fun httpError(code: Int, jsonBody: String): HttpException {
        return HttpException(
            Response.error<Any>(
                code,
                jsonBody.toResponseBody("application/json".toMediaType())
            )
        )
    }

    private fun fakeApi(handlers: Map<String, () -> Any>): ZevraApiService {
        return Proxy.newProxyInstance(
            ZevraApiService::class.java.classLoader,
            arrayOf(ZevraApiService::class.java)
        ) { _, method, _ ->
            handlers[method.name]?.invoke()
                ?: error("Unexpected API call: ${method.name}")
        } as ZevraApiService
    }
}
