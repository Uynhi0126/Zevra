package com.zevra.android

import com.zevra.android.data.local.MockDataSource
import com.zevra.android.data.repository.MockBookingRepository
import com.zevra.android.data.repository.MockBusinessRepository
import com.zevra.android.data.repository.MockFavoriteRepository
import com.zevra.android.data.repository.MockReviewRepository
import com.zevra.android.domain.model.Booking
import com.zevra.android.domain.model.BookingStatus
import com.zevra.android.domain.model.BusinessStatus
import com.zevra.android.domain.model.City
import com.zevra.android.domain.model.DiningArea
import com.zevra.android.domain.model.DiningAreaType
import com.zevra.android.domain.model.DomainType
import com.zevra.android.domain.model.Service
import com.zevra.android.domain.model.Staff
import com.zevra.android.domain.model.User
import com.zevra.android.domain.model.WorkingHour
import com.zevra.android.domain.repository.AuthRepository
import com.zevra.android.domain.repository.CityRepository
import com.zevra.android.domain.usecase.CalculateBeautyBookingSummaryUseCase
import com.zevra.android.domain.usecase.CancellationEligibility
import com.zevra.android.domain.usecase.CheckBookingCancellationUseCase
import com.zevra.android.domain.usecase.GetAvailableTimeSlotsUseCase
import com.zevra.android.domain.usecase.GetQualifiedStaffUseCase
import com.zevra.android.utils.Formatters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class BookingUseCasesTest {

    private val mockDataSource = MockDataSource()
    private val summaryUseCase = CalculateBeautyBookingSummaryUseCase()
    private val qualifiedStaffUseCase = GetQualifiedStaffUseCase()
    private val timeSlotsUseCase = GetAvailableTimeSlotsUseCase()
    private val cancellationUseCase = CheckBookingCancellationUseCase()

    private fun fakeAuthRepository(initialUser: User? = mockDataSource.demoAccounts["emma.nguyen@zevra.vn"]?.second): Pair<AuthRepository, MutableStateFlow<User?>> {
        val userFlow = MutableStateFlow(initialUser)
        val repo = object : AuthRepository {
            override val currentUser: Flow<User?> = userFlow
            override suspend fun login(email: String, password: String): Result<User> {
                val user = mockDataSource.demoAccounts[email.trim().lowercase()]?.second
                    ?: return Result.failure(IllegalArgumentException("Not found"))
                userFlow.value = user
                return Result.success(user)
            }
            override suspend fun register(fullName: String, email: String, phone: String, password: String): Result<User> =
                Result.failure(UnsupportedOperationException())
            override suspend fun restoreSession(): Result<User?> = Result.success(userFlow.value)
            override suspend fun requestPasswordReset(email: String): Result<Unit> = Result.success(Unit)
            override suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> = Result.success(Unit)
            override suspend fun logout() { userFlow.value = null }
            override suspend fun updateProfile(fullName: String, email: String, phone: String, avatarUrl: String?): Result<User> =
                Result.failure(UnsupportedOperationException())
        }
        return repo to userFlow
    }

    private fun fakeCityRepository(initialCityId: Int = 1): CityRepository {
        val preferredCityFlow = MutableStateFlow(initialCityId)
        val citiesFlow = MutableStateFlow(mockDataSource.cities)
        return object : CityRepository {
            override val preferredCityId: Flow<Int> = preferredCityFlow
            override fun observeCities(): Flow<List<City>> = citiesFlow
            override suspend fun getCities(): List<City> = citiesFlow.value
            override suspend fun getCityById(cityId: Int): City? = citiesFlow.value.firstOrNull { it.id == cityId }
            override suspend fun setPreferredCity(cityId: Int) { preferredCityFlow.value = cityId }
            override suspend fun setCityActive(cityId: Int, isActive: Boolean) {
                citiesFlow.value = citiesFlow.value.map { if (it.id == cityId) it.copy(isActive = isActive) else it }
            }
        }
    }

    @Test
    fun `taxonomy has exactly 2 domains and 8 official main categories`() {
        val categories = mockDataSource.categories
        assertEquals(8, categories.size)
        val beautyIds = categories.filter { it.domainType == DomainType.BEAUTY_WELLNESS }.map { it.id }.toSet()
        val foodIds = categories.filter { it.domainType == DomainType.FOOD_DRINK }.map { it.id }.toSet()

        assertEquals(setOf("cat_hair_salon", "cat_nail", "cat_spa_skincare", "cat_makeup"), beautyIds)
        assertEquals(setOf("cat_restaurant", "cat_cafe", "cat_beverage_tea", "cat_dessert_bakery"), foodIds)
    }

    @Test
    fun `public discovery excludes pending and suspended businesses`() = runBlocking {
        val businessRepo = MockBusinessRepository(mockDataSource)
        val hcmPublic = businessRepo.observeBusinessesByCity(1).first()

        assertTrue(hcmPublic.all { it.status == BusinessStatus.APPROVED && it.isActive })
        assertNull(businessRepo.getBusinessById("biz_pending_salon"))
        assertNull(businessRepo.getBusinessById("biz_suspended_bistro"))
    }

    @Test
    fun `beauty booking summary sums prices and exact durations without artificial minimum`() {
        val shortServices = listOf(
            Service(
                id = "svc_quick",
                businessId = "biz_1",
                name = "Quick Trim",
                description = "15 min fringe trim",
                durationMinutes = 15,
                priceVnd = 90_000L,
                categoryName = "Hair Salon",
                imageUrl = "",
                isActive = true
            )
        )
        val result = summaryUseCase(shortServices)

        assertEquals(90_000L, result.totalPriceVnd)
        assertEquals(15, result.totalDurationMinutes)
    }

    @Test
    fun `qualified staff filters out inactive staff and specialists missing any selected service`() {
        val beautyBiz = mockDataSource.businesses.first { it.id == "biz_luna_hair" }
        val activeStaff = beautyBiz.staff.first()
        val inactiveStaff = activeStaff.copy(id = "stf_inactive", isAvailable = false)
        val allServiceIds = beautyBiz.services.map { it.id }.toSet()

        val qualified = qualifiedStaffUseCase(beautyBiz.staff + inactiveStaff, allServiceIds)

        assertTrue(qualified.none { it.id == "stf_inactive" })
        assertTrue(qualified.all { staff -> staff.isAvailable && allServiceIds.all { staff.qualifiedServiceIds.contains(it) } })
    }

    @Test
    fun `staff overlapping confirmed booking marks conflicting time slots unavailable`() {
        val beautyBiz = mockDataSource.businesses.first { it.id == "biz_luna_hair" }
        val staff = beautyBiz.staff.first()
        val targetDate = generateSequence(LocalDate.now().plusDays(1)) { it.plusDays(1) }
            .first { it.dayOfWeek != DayOfWeek.MONDAY }
        val existing = Booking(
            id = "bk_test",
            bookingCode = "ZV-999999",
            customerId = "user_emma",
            businessId = beautyBiz.id,
            businessName = beautyBiz.name,
            businessImageUrl = beautyBiz.coverImageUrl,
            businessAddress = beautyBiz.address,
            businessCategory = beautyBiz.categoryName,
            domainType = DomainType.BEAUTY_WELLNESS,
            staffId = staff.id,
            staffName = staff.name,
            date = targetDate,
            startTime = LocalTime.of(14, 0),
            endTime = LocalTime.of(15, 0),
            totalDurationMinutes = 60,
            totalPriceVnd = 500_000L,
            status = BookingStatus.CONFIRMED,
            createdAt = LocalDateTime.now()
        )

        val slots = timeSlotsUseCase(
            business = beautyBiz,
            staff = staff,
            date = targetDate,
            totalDurationMinutes = 60,
            existingStaffBookings = listOf(existing)
        )

        val twoPmSlot = slots.firstOrNull { it.time == LocalTime.of(14, 0) }
        assertNotNull(twoPmSlot)
        assertFalse(twoPmSlot!!.isAvailable)
    }

    @Test
    fun `same-day slots do not impose extra 30-minute lead buffer beyond current time`() {
        val beautyBiz = mockDataSource.businesses.first { it.id == "biz_luna_hair" }
        val targetDate = LocalDate.now()
        val activeStaff: Staff = beautyBiz.staff.first { s ->
            s.workingHours.firstOrNull { it.dayOfWeek == targetDate.dayOfWeek }?.isDayOff == false
        }
        val simulatedNow = LocalDateTime.of(targetDate, LocalTime.of(10, 15))

        val slots = timeSlotsUseCase(
            business = beautyBiz,
            staff = activeStaff,
            date = targetDate,
            totalDurationMinutes = 45,
            existingStaffBookings = emptyList(),
            now = simulatedNow
        )

        val tenThirtySlot = slots.firstOrNull { it.time == LocalTime.of(10, 30) }
        val tenSlot = slots.firstOrNull { it.time == LocalTime.of(10, 0) }
        assertNotNull(tenThirtySlot)
        assertTrue(tenThirtySlot!!.isAvailable)
        if (tenSlot != null) {
            assertFalse(tenSlot.isAvailable)
        }
    }

    @Test
    fun `booking window rejects dates beyond 30 days`() {
        val beautyBiz = mockDataSource.businesses.first { it.id == "biz_luna_hair" }
        val staff = beautyBiz.staff.first()
        val tooFar = LocalDate.now().plusDays(31)

        val slots = timeSlotsUseCase(
            business = beautyBiz,
            staff = staff,
            date = tooFar,
            totalDurationMinutes = 60,
            existingStaffBookings = emptyList()
        )

        assertTrue(slots.isEmpty())
    }

    @Test
    fun `dining slots enforce table capacity and repository assigns table id with zero price`() = runBlocking {
        val restaurant = mockDataSource.businesses.first { it.id == "biz_the_garden" }
        val area = restaurant.diningAreas.first()
        val maxActiveCapacity = area.tables.filter { it.isActive }.maxOf { it.capacity }
        val tooManyGuests = maxActiveCapacity + 5

        val emptySlots = timeSlotsUseCase.getDiningSlots(
            business = restaurant,
            diningArea = area,
            guestCount = tooManyGuests,
            date = LocalDate.now().plusDays(2),
            existingAreaBookings = emptyList()
        )
        assertTrue(emptySlots.isEmpty())

        val (authRepo, _) = fakeAuthRepository()
        val bookingRepo = MockBookingRepository(mockDataSource, authRepo, fakeCityRepository(1), cancellationUseCase)
        val reservation = bookingRepo.createDiningReservation(
            business = restaurant,
            guestCount = 2,
            diningArea = area,
            date = LocalDate.now().plusDays(3),
            startTime = LocalTime.of(18, 0),
            specialRequests = "Window corner if possible"
        ).getOrThrow()

        assertEquals("user_emma", reservation.customerId)
        assertEquals(BookingStatus.CONFIRMED, reservation.status)
        assertEquals(0L, reservation.totalPriceVnd)
        assertEquals(GetAvailableTimeSlotsUseCase.DINING_DURATION_MINUTES.toInt(), reservation.totalDurationMinutes)
        assertNotNull(reservation.diningTableId)
        assertTrue(area.tables.any { it.id == reservation.diningTableId && it.capacity >= 2 })
    }

    @Test
    fun `customer cancellation allowed at or beyond 2 hours and blocked inside 2 hours or non-confirmed`() {
        val now = LocalDateTime.of(2026, 11, 20, 12, 0)
        val baseBooking = Booking(
            id = "bk_cancel_test",
            bookingCode = "ZV-123456",
            customerId = "user_emma",
            businessId = "biz_luna_hair",
            businessName = "Luna Hair Studio",
            businessImageUrl = "",
            businessAddress = "48 Ngô Đức Kế",
            businessCategory = "Hair Salon",
            domainType = DomainType.BEAUTY_WELLNESS,
            date = LocalDate.of(2026, 11, 20),
            startTime = LocalTime.of(14, 0),
            endTime = LocalTime.of(15, 0),
            totalDurationMinutes = 60,
            totalPriceVnd = 480_000L,
            status = BookingStatus.CONFIRMED,
            createdAt = now.minusDays(1)
        )

        val exactTwoHours = cancellationUseCase(baseBooking, now)
        assertTrue(exactTwoHours is CancellationEligibility.Eligible)

        val insideTwoHoursBooking = baseBooking.copy(startTime = LocalTime.of(13, 30))
        val ineligibleResult = cancellationUseCase(insideTwoHoursBooking, now)
        assertTrue(ineligibleResult is CancellationEligibility.Ineligible)

        val completedBooking = baseBooking.copy(status = BookingStatus.COMPLETED, startTime = LocalTime.of(18, 0))
        assertTrue(cancellationUseCase(completedBooking, now) is CancellationEligibility.Ineligible)
    }

    @Test
    fun `review submission requires completed customer-owned booking and rejects duplicates`() = runBlocking {
        val (authRepo, _) = fakeAuthRepository()
        val bookingRepo = MockBookingRepository(mockDataSource, authRepo, fakeCityRepository(1), cancellationUseCase)
        val reviewRepo = MockReviewRepository(mockDataSource, authRepo, bookingRepo)

        // Confirmed booking bk_101 cannot be reviewed yet
        val confirmedAttempt = reviewRepo.submitReview(
            bookingId = "bk_101",
            businessId = "biz_luna_hair",
            businessName = "Luna Hair Studio",
            rating = 5.0,
            comment = "Great cut!"
        )
        assertTrue(confirmedAttempt.isFailure)

        // Completed booking bk_105 belonging to user_emma succeeds once, then fails on duplicate
        val firstReview = reviewRepo.submitReview(
            bookingId = "bk_105",
            businessId = "biz_rose_nail",
            businessName = "Rose Nail Studio",
            rating = 5.0,
            comment = "Spotless soft gel manicure and super attentive nail artist."
        )
        assertTrue(firstReview.isSuccess)

        val duplicateAttempt = reviewRepo.submitReview(
            bookingId = "bk_105",
            businessId = "biz_rose_nail",
            businessName = "Rose Nail Studio",
            rating = 4.0,
            comment = "Second review should be rejected."
        )
        assertTrue(duplicateAttempt.isFailure)
    }

    @Test
    fun `favorites allow approved active business and ignore non-approved business`() = runBlocking {
        val favRepo = MockFavoriteRepository(mockDataSource)
        val added = favRepo.toggleFavorite("user_emma", "biz_velvet_makeup").getOrThrow()
        assertTrue(added)

        val rejected = favRepo.toggleFavorite("user_emma", "biz_pending_salon").getOrThrow()
        assertFalse(rejected)
    }

    @Test
    fun `booking snapshots business location immutably when preferred city changes`() = runBlocking {
        val (authRepo, _) = fakeAuthRepository()
        val fakeCityRepo = fakeCityRepository(initialCityId = 2)
        val bookingRepo = MockBookingRepository(mockDataSource, authRepo, fakeCityRepo, cancellationUseCase)
        val hanoiBeauty = mockDataSource.businesses.first {
            it.cityId == 2 && it.domainType == DomainType.BEAUTY_WELLNESS && it.status == BusinessStatus.APPROVED
        }
        val service = hanoiBeauty.services.first()
        val staff = hanoiBeauty.staff.first { it.qualifiedServiceIds.contains(service.id) }

        val validDate = generateSequence(LocalDate.now().plusDays(1)) { it.plusDays(1) }
            .first { it.dayOfWeek != DayOfWeek.TUESDAY }
        val created = bookingRepo.createBeautyBooking(
            business = hanoiBeauty,
            services = listOf(service),
            staff = staff,
            date = validDate,
            startTime = LocalTime.of(11, 0),
            specialRequests = null
        ).getOrThrow()

        // Switch preferred discovery city to TP. Ho Chi Minh (1)
        fakeCityRepo.setPreferredCity(1)

        val stored = bookingRepo.getBookingById(created.id).getOrThrow()
        assertEquals(2, stored.businessCityId)
        assertEquals("Hà Nội", stored.businessCityName)
        assertEquals(hanoiBeauty.district, stored.businessDistrict)
        assertEquals(hanoiBeauty.ward, stored.businessWard)
    }

    @Test
    fun `multi-city business search returns only venues matching requested cityId`() = runBlocking {
        val businessRepo = MockBusinessRepository(mockDataSource)
        val hanoiBusinesses = businessRepo.observeBusinessesByCity(2).first()
        val danangBusinesses = businessRepo.observeBusinessesByCity(3).first()

        assertTrue(hanoiBusinesses.isNotEmpty())
        assertTrue(hanoiBusinesses.all { it.cityId == 2 && it.status == BusinessStatus.APPROVED })
        assertTrue(danangBusinesses.isNotEmpty())
        assertTrue(danangBusinesses.all { it.cityId == 3 && it.status == BusinessStatus.APPROVED })
    }

    @Test
    fun `formatFullAddress joins street ward district and city without duplicates`() {
        val formatted = Formatters.formatFullAddress(
            address = "42 Lê Lợi",
            ward = "Bến Nghé",
            district = "Quận 1",
            cityName = "TP. Hồ Chí Minh"
        )
        assertEquals("42 Lê Lợi, Bến Nghé, Quận 1, TP. Hồ Chí Minh", formatted)
    }

    // ==================== FIX-07 REGRESSION TESTS (1..10) ====================

    @Test
    fun `regression 01 dining reservation rejects area with empty tables despite aggregate counts`() = runBlocking {
        val restaurant = mockDataSource.businesses.first { it.id == "biz_the_garden" }
        val areaWithNoTables = DiningArea(
            id = "area_empty_tables",
            businessId = restaurant.id,
            type = DiningAreaType.INDOOR,
            name = "Legacy Aggregate Only",
            description = "Area with aggregate metadata but zero individual tables",
            maxTableCapacity = 8,
            totalTables = 10,
            tables = emptyList(),
            isAvailable = true
        )
        val (authRepo, _) = fakeAuthRepository()
        val bookingRepo = MockBookingRepository(mockDataSource, authRepo, fakeCityRepository(1), cancellationUseCase)

        val result = bookingRepo.createDiningReservation(
            business = restaurant,
            guestCount = 2,
            diningArea = areaWithNoTables,
            date = LocalDate.now().plusDays(3),
            startTime = LocalTime.of(18, 0),
            specialRequests = null
        )

        assertTrue(result.isFailure)
    }

    @Test
    fun `regression 02 dining slot generation returns empty when area has no active tables`() {
        val restaurant = mockDataSource.businesses.first { it.id == "biz_the_garden" }
        val areaWithOnlyInactiveTables = restaurant.diningAreas.first().let { base ->
            base.copy(tables = base.tables.map { it.copy(isActive = false) })
        }

        val slotsFromInactive = timeSlotsUseCase.getDiningSlots(
            business = restaurant,
            diningArea = areaWithOnlyInactiveTables,
            guestCount = 2,
            date = LocalDate.now().plusDays(2),
            existingAreaBookings = emptyList()
        )
        val slotsFromEmpty = timeSlotsUseCase.getDiningSlots(
            business = restaurant,
            diningArea = areaWithOnlyInactiveTables.copy(tables = emptyList()),
            guestCount = 2,
            date = LocalDate.now().plusDays(2),
            existingAreaBookings = emptyList()
        )

        assertTrue(slotsFromInactive.isEmpty())
        assertTrue(slotsFromEmpty.isEmpty())
    }

    @Test
    fun `regression 03 unauthenticated customer cannot create beauty or dining bookings`() = runBlocking {
        val (authRepo, _) = fakeAuthRepository(initialUser = null)
        val bookingRepo = MockBookingRepository(mockDataSource, authRepo, fakeCityRepository(1), cancellationUseCase)

        val beautyBiz = mockDataSource.businesses.first { it.id == "biz_luna_hair" }
        val beautyAttempt = bookingRepo.createBeautyBooking(
            business = beautyBiz,
            services = listOf(beautyBiz.services.first()),
            staff = beautyBiz.staff.first(),
            date = LocalDate.now().plusDays(3),
            startTime = LocalTime.of(11, 0),
            specialRequests = null
        )
        assertTrue(beautyAttempt.isFailure)

        val diningBiz = mockDataSource.businesses.first { it.id == "biz_the_garden" }
        val diningAttempt = bookingRepo.createDiningReservation(
            business = diningBiz,
            guestCount = 2,
            diningArea = diningBiz.diningAreas.first(),
            date = LocalDate.now().plusDays(3),
            startTime = LocalTime.of(18, 0),
            specialRequests = null
        )
        assertTrue(diningAttempt.isFailure)
    }

    @Test
    fun `regression 04 customer cannot access another customer booking details`() = runBlocking {
        // Signed in as user_emma; bk_106_hist belongs to user_minhanh
        val (authRepo, _) = fakeAuthRepository()
        val bookingRepo = MockBookingRepository(mockDataSource, authRepo, fakeCityRepository(1), cancellationUseCase)

        val otherUsersBooking = bookingRepo.getBookingById("bk_106_hist")
        assertTrue(otherUsersBooking.isFailure)

        val ownBooking = bookingRepo.getBookingById("bk_101")
        assertTrue(ownBooking.isSuccess)
    }

    @Test
    fun `regression 05 customer cannot cancel another customer booking`() = runBlocking {
        // Signed in as user_emma; bk_staff_block_1 is CONFIRMED tomorrow belonging to user_minhanh
        val (authRepo, _) = fakeAuthRepository()
        val bookingRepo = MockBookingRepository(mockDataSource, authRepo, fakeCityRepository(1), cancellationUseCase)

        val cancelOther = bookingRepo.cancelBooking("bk_staff_block_1")
        assertTrue(cancelOther.isFailure)
    }

    @Test
    fun `regression 06 current customer identity scopes observed bookings and blocks review of other customer booking`() = runBlocking {
        val minhAnh = mockDataSource.demoAccounts["minhanh.tran@zevra.vn"]!!.second
        val (authRepo, userFlow) = fakeAuthRepository(initialUser = minhAnh)
        val bookingRepo = MockBookingRepository(mockDataSource, authRepo, fakeCityRepository(1), cancellationUseCase)
        val reviewRepo = MockReviewRepository(mockDataSource, authRepo, bookingRepo)

        val minhAnhBookings = bookingRepo.observeBookingsForCurrentUser().first()
        assertTrue(minhAnhBookings.isNotEmpty())
        assertTrue(minhAnhBookings.all { it.customerId == minhAnh.id })

        // Switch to guest (logged out): current bookings flow must emit emptyList
        userFlow.value = null
        assertTrue(bookingRepo.observeBookingsForCurrentUser().first().isEmpty())

        // Switch back to Minh Anh and attempt to review Emma's completed booking bk_105
        userFlow.value = minhAnh
        val reviewOther = reviewRepo.submitReview(
            bookingId = "bk_105",
            businessId = "biz_rose_nail",
            businessName = "Rose Nail Studio",
            rating = 5.0,
            comment = "Should not be allowed"
        )
        assertTrue(reviewOther.isFailure)
    }

    @Test
    fun `regression 07 slot generation prevents midnight wraparound and terminates cleanly near 23_59`() {
        val targetDate = generateSequence(LocalDate.now().plusDays(1)) { it.plusDays(1) }
            .first { it.dayOfWeek != DayOfWeek.MONDAY }
        val lateRestaurant = mockDataSource.businesses.first { it.id == "biz_the_garden" }.copy(
            workingHours = DayOfWeek.entries.map {
                WorkingHour(dayOfWeek = it, openTime = LocalTime.of(22, 0), closeTime = LocalTime.of(23, 59), isClosed = false)
            }
        )
        val slots = timeSlotsUseCase.getDiningSlots(
            business = lateRestaurant,
            diningArea = lateRestaurant.diningAreas.first(),
            guestCount = 2,
            date = targetDate,
            existingAreaBookings = emptyList(),
            now = LocalDateTime.of(LocalDate.now(), LocalTime.of(9, 0))
        )

        // With 90-min dining duration and 23:59 close, 22:00 (ends 23:30) is valid; 22:30 (ends 00:00 next day) and 23:00 (00:30) cross midnight and must NOT appear.
        assertEquals(listOf(LocalTime.of(22, 0)), slots.map { it.time })
    }

    @Test
    fun `regression 08 booking creation rejects bookings crossing midnight or exceeding closing time`() = runBlocking {
        val (authRepo, _) = fakeAuthRepository()
        val bookingRepo = MockBookingRepository(mockDataSource, authRepo, fakeCityRepository(1), cancellationUseCase)
        val targetDate = generateSequence(LocalDate.now().plusDays(1)) { it.plusDays(1) }
            .first { it.dayOfWeek != DayOfWeek.MONDAY }
        val lateRestaurant = mockDataSource.businesses.first { it.id == "biz_the_garden" }.copy(
            workingHours = DayOfWeek.entries.map {
                WorkingHour(dayOfWeek = it, openTime = LocalTime.of(17, 0), closeTime = LocalTime.of(23, 30), isClosed = false)
            }
        )

        // 23:00 + 90m = 00:30 next day -> LocalTime-only comparison used to wrap around (00:30 <= 23:30) and falsely succeed!
        val midnightWrapAttempt = bookingRepo.createDiningReservation(
            business = lateRestaurant,
            guestCount = 2,
            diningArea = lateRestaurant.diningAreas.first(),
            date = targetDate,
            startTime = LocalTime.of(23, 0),
            specialRequests = null
        )
        assertTrue(midnightWrapAttempt.isFailure)

        // Same-day beauty late slot crossing midnight must also be rejected
        val beautyBiz = mockDataSource.businesses.first { it.id == "biz_luna_hair" }.let { biz ->
            biz.copy(
                workingHours = DayOfWeek.entries.map {
                    WorkingHour(dayOfWeek = it, openTime = LocalTime.of(9, 0), closeTime = LocalTime.of(23, 50), isClosed = false)
                }
            )
        }
        val lateStaff = beautyBiz.staff.first().let { stf ->
            stf.copy(
                workingHours = DayOfWeek.entries.map {
                    stf.workingHours.first().copy(dayOfWeek = it, startTime = LocalTime.of(9, 0), endTime = LocalTime.of(23, 50), isDayOff = false)
                }
            )
        }
        val beautyMidnightAttempt = bookingRepo.createBeautyBooking(
            business = beautyBiz,
            services = listOf(beautyBiz.services.first()), // 60 min
            staff = lateStaff,
            date = targetDate,
            startTime = LocalTime.of(23, 15),
            specialRequests = null
        )
        assertTrue(beautyMidnightAttempt.isFailure)
    }

    @Test
    fun `regression 09 review submission allows rating without undocumented minimum comment length`() = runBlocking {
        val (authRepo, _) = fakeAuthRepository()
        val bookingRepo = MockBookingRepository(mockDataSource, authRepo, fakeCityRepository(1), cancellationUseCase)
        val reviewRepo = MockReviewRepository(mockDataSource, authRepo, bookingRepo)

        val shortCommentReview = reviewRepo.submitReview(
            bookingId = "bk_105",
            businessId = "biz_rose_nail",
            businessName = "Rose Nail Studio",
            rating = 5.0,
            comment = "Ok"
        )
        assertTrue(shortCommentReview.isSuccess)
    }

    @Test
    fun `regression 10 seeded reviews reference valid completed bookings and dining areas have active tables`() {
        val bookingsById = mockDataSource.initialBookings.associateBy { it.id }
        val customerIds = mockDataSource.demoAccounts.values.map { it.second.id }.toSet()

        assertTrue(mockDataSource.initialReviews.isNotEmpty())
        mockDataSource.initialReviews.forEach { review ->
            val booking = bookingsById[review.bookingId]
            assertNotNull("Missing booking for review ${review.id}", booking)
            assertEquals(BookingStatus.COMPLETED, booking!!.status)
            assertEquals(review.userId, booking.customerId)
            assertEquals(review.businessId, booking.businessId)
            assertTrue(customerIds.contains(review.userId))
        }

        val approvedDiningBusinesses = mockDataSource.businesses.filter {
            it.domainType == DomainType.FOOD_DRINK && it.status == BusinessStatus.APPROVED && it.isActive
        }
        assertTrue(approvedDiningBusinesses.isNotEmpty())
        approvedDiningBusinesses.forEach { biz ->
            assertTrue(biz.diningAreas.isNotEmpty())
            biz.diningAreas.forEach { area ->
                assertTrue("Area ${area.id} must have active tables", area.tables.any { it.isActive && it.capacity > 0 })
            }
        }
    }
}
