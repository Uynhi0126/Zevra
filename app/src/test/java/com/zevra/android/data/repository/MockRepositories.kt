package com.zevra.android.data.repository

import com.zevra.android.data.local.MockDataSource
import com.zevra.android.data.local.datastore.UserPreferencesDataStore
import com.zevra.android.domain.model.AppNotification
import com.zevra.android.domain.model.Booking
import com.zevra.android.domain.model.BookingService
import com.zevra.android.domain.model.BookingStatus
import com.zevra.android.domain.model.Business
import com.zevra.android.domain.model.BusinessStatus
import com.zevra.android.domain.model.Category
import com.zevra.android.domain.model.City
import com.zevra.android.domain.model.DiningArea
import com.zevra.android.domain.model.DomainType
import com.zevra.android.domain.model.FaqItem
import com.zevra.android.domain.model.Review
import com.zevra.android.domain.model.Service
import com.zevra.android.domain.model.Staff
import com.zevra.android.domain.model.User
import com.zevra.android.domain.model.UserRole
import com.zevra.android.domain.model.UserSettings
import com.zevra.android.domain.repository.AuthRepository
import com.zevra.android.domain.repository.BookingRepository
import com.zevra.android.domain.repository.BusinessRepository
import com.zevra.android.domain.repository.CityRepository
import com.zevra.android.domain.repository.FavoriteRepository
import com.zevra.android.domain.repository.ReviewRepository
import com.zevra.android.domain.repository.SettingsRepository
import com.zevra.android.domain.usecase.CancellationEligibility
import com.zevra.android.domain.usecase.CheckBookingCancellationUseCase
import com.zevra.android.domain.usecase.GetAvailableTimeSlotsUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MockAuthRepository @Inject constructor(
    private val mockDataSource: MockDataSource,
    private val preferencesDataStore: UserPreferencesDataStore
) : AuthRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _currentUser = MutableStateFlow<User?>(null)
    override val currentUser: Flow<User?> = _currentUser

    init {
        scope.launch {
            val savedUserId = preferencesDataStore.loggedInUserId.first()
            val savedCityId = preferencesDataStore.preferredCityId.first()
            if (savedUserId != null) {
                val user = mockDataSource.demoAccounts.values
                    .map { it.second }
                    .firstOrNull {
                        it.id == savedUserId &&
                            !it.isLocked &&
                            it.isActive &&
                            it.role == UserRole.CUSTOMER
                    }
                if (user != null) {
                    _currentUser.value = user.copy(preferredCityId = savedCityId)
                } else {
                    preferencesDataStore.setLoggedInUserId(null)
                }
            }
        }
    }

    override suspend fun login(email: String, password: String): Result<User> {
        delay(250)
        val normalizedEmail = email.trim().lowercase()
        val entry = mockDataSource.demoAccounts[normalizedEmail]
            ?: return Result.failure(IllegalArgumentException("No account found with this email address."))

        if (entry.first != password) {
            return Result.failure(IllegalArgumentException("Incorrect password. Please try again."))
        }

        val candidate = entry.second
        // BR-ACC-005: Locked or disabled accounts cannot log in
        if (candidate.isLocked || !candidate.isActive) {
            return Result.failure(IllegalStateException("Your account is locked or disabled and cannot sign in."))
        }
        // Customer mobile app scope (Sec. 1 & Sec. 16): Provider/Staff/Admin use web portals
        if (candidate.role != UserRole.CUSTOMER) {
            return Result.failure(IllegalStateException("This mobile app is exclusively for Customer accounts. Please use the Zevra web portal."))
        }

        val savedCityId = preferencesDataStore.preferredCityId.first()
        val user = candidate.copy(preferredCityId = savedCityId)
        preferencesDataStore.setLoggedInUserId(user.id)
        _currentUser.value = user
        return Result.success(user)
    }

    override suspend fun register(
        fullName: String,
        email: String,
        phone: String,
        password: String
    ): Result<User> {
        delay(250)
        val normalizedEmail = email.trim().lowercase()
        if (mockDataSource.demoAccounts.containsKey(normalizedEmail)) {
            return Result.failure(IllegalStateException("An account with this email already exists."))
        }
        val savedCityId = preferencesDataStore.preferredCityId.first()
        // BR-ACC-004 & BR-ACC-007: Self-registration always creates CUSTOMER role
        val newUser = User(
            id = "user_${UUID.randomUUID().toString().take(8)}",
            fullName = fullName.trim(),
            email = normalizedEmail,
            phone = phone.trim(),
            avatarUrl = "https://images.unsplash.com/photo-1544005313-94ddf0286df2?auto=format&fit=crop&w=300&q=80",
            preferredCityId = savedCityId,
            role = UserRole.CUSTOMER,
            isActive = true,
            isLocked = false
        )
        mockDataSource.demoAccounts[normalizedEmail] = password to newUser
        preferencesDataStore.setLoggedInUserId(newUser.id)
        _currentUser.value = newUser
        return Result.success(newUser)
    }

    override suspend fun requestPasswordReset(email: String): Result<Unit> {
        delay(200)
        val normalizedEmail = email.trim().lowercase()
        return if (normalizedEmail.contains("@")) {
            Result.success(Unit)
        } else {
            Result.failure(IllegalArgumentException("Please enter a valid email address."))
        }
    }

    override suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> {
        delay(200)
        val user = _currentUser.value
            ?: return Result.failure(IllegalStateException("You must be signed in."))
        val entry = mockDataSource.demoAccounts[user.email]
        if (entry != null && entry.first != currentPassword) {
            return Result.failure(IllegalArgumentException("Current password does not match."))
        }
        if (newPassword.length < 6) {
            return Result.failure(IllegalArgumentException("New password must be at least 6 characters."))
        }
        mockDataSource.demoAccounts[user.email] = newPassword to user
        return Result.success(Unit)
    }

    override suspend fun logout() {
        preferencesDataStore.setLoggedInUserId(null)
        _currentUser.value = null
    }

    override suspend fun updateProfile(
        fullName: String,
        email: String,
        phone: String,
        avatarUrl: String?
    ): Result<User> {
        delay(180)
        val existing = _currentUser.value
            ?: return Result.failure(IllegalStateException("No active session."))
        val normalizedEmail = email.trim().lowercase()
        if (normalizedEmail != existing.email && mockDataSource.demoAccounts.containsKey(normalizedEmail)) {
            return Result.failure(IllegalStateException("This email address is already registered to another account."))
        }
        val updated = existing.copy(
            fullName = fullName.trim(),
            email = normalizedEmail,
            phone = phone.trim(),
            avatarUrl = avatarUrl ?: existing.avatarUrl
        )
        val currentPass = mockDataSource.demoAccounts[existing.email]?.first ?: "Password123"
        mockDataSource.demoAccounts.remove(existing.email)
        mockDataSource.demoAccounts[normalizedEmail] = currentPass to updated
        _currentUser.value = updated
        return Result.success(updated)
    }
}

@Singleton
class MockCityRepository @Inject constructor(
    mockDataSource: MockDataSource,
    private val preferencesDataStore: UserPreferencesDataStore
) : CityRepository {

    private val citiesFlow = MutableStateFlow(mockDataSource.cities)

    override val preferredCityId: Flow<Int> = preferencesDataStore.preferredCityId

    override fun observeCities(): Flow<List<City>> = citiesFlow

    override suspend fun getCities(): List<City> = citiesFlow.value

    override suspend fun getCityById(cityId: Int): City? =
        citiesFlow.value.firstOrNull { it.id == cityId }

    override suspend fun setPreferredCity(cityId: Int) {
        preferencesDataStore.setPreferredCityId(cityId)
    }

    override suspend fun setCityActive(cityId: Int, isActive: Boolean) {
        citiesFlow.update { list ->
            list.map { city -> if (city.id == cityId) city.copy(isActive = isActive) else city }
        }
    }
}

@Singleton
class MockBusinessRepository @Inject constructor(
    private val mockDataSource: MockDataSource
) : BusinessRepository {

    private val businessesFlow = MutableStateFlow(mockDataSource.businesses)
    private val categoriesFlow = MutableStateFlow(mockDataSource.categories)

    private fun Business.isPubliclyAvailable(): Boolean =
        status == BusinessStatus.APPROVED && isActive

    override suspend fun getBusinessesPage(
        provinceName: String?,
        domainType: DomainType?,
        categoryId: String?,
        query: String?,
        page: Int,
        size: Int
    ): Result<com.zevra.android.domain.model.PagedResult<Business>> {
        val items = businessesFlow.value.filter { it.isPubliclyAvailable() }
        return Result.success(com.zevra.android.domain.model.PagedResult(items, page, size, items.size.toLong()))
    }

    override suspend fun getCategories(domainType: DomainType?): Result<List<Category>> =
        Result.success(categoriesFlow.value.filter { domainType == null || it.domainType == domainType })

    override suspend fun getBusinessDetail(businessId: String): Result<Business> =
        getBusinessById(businessId)?.let { Result.success(it) }
            ?: Result.failure(IllegalArgumentException("Business not found"))

    override fun observeAllBusinesses(): Flow<List<Business>> = businessesFlow

    // BR-BUS-005, BR-BUS-008, BR-BUS-014: Customer discovery only exposes APPROVED & active businesses
    override fun observeBusinessesByCity(cityId: Int): Flow<List<Business>> =
        businessesFlow.map { list ->
            list.filter { it.cityId == cityId && it.isPubliclyAvailable() }
        }

    override fun observeCategories(): Flow<List<Category>> = categoriesFlow

    override suspend fun getBusinessById(businessId: String): Business? =
        businessesFlow.value.firstOrNull { it.id == businessId && it.isPubliclyAvailable() }

    override suspend fun getServicesForBusiness(businessId: String): List<Service> =
        getBusinessById(businessId)?.services?.filter { it.isActive }.orEmpty()

    override suspend fun getStaffForBusiness(businessId: String): List<Staff> =
        getBusinessById(businessId)?.staff?.filter { it.isAvailable }.orEmpty()

    override suspend fun searchBusinesses(
        cityId: Int,
        query: String,
        domainType: DomainType?,
        categoryId: String?
    ): List<Business> {
        val q = query.trim().lowercase()
        return businessesFlow.value.filter { business ->
            val matchesPublic = business.isPubliclyAvailable()
            val matchesCity = business.cityId == cityId
            val matchesDomain = domainType == null || business.domainType == domainType
            val matchesCategory = categoryId == null || business.categoryId == categoryId
            val matchesQuery = q.isBlank() ||
                business.name.lowercase().contains(q) ||
                business.categoryName.lowercase().contains(q) ||
                business.district.lowercase().contains(q) ||
                business.ward.lowercase().contains(q) ||
                business.services.any { it.isActive && it.name.lowercase().contains(q) } ||
                business.cuisines.any { it.lowercase().contains(q) }
            matchesPublic && matchesCity && matchesDomain && matchesCategory && matchesQuery
        }
    }

    override suspend fun createOrUpdateBusiness(business: Business): Result<Business> {
        if (business.name.isBlank() || business.address.isBlank() || business.district.isBlank()) {
            return Result.failure(IllegalArgumentException("Business name, address, and district are required."))
        }
        businessesFlow.update { current ->
            val exists = current.any { it.id == business.id }
            if (exists) current.map { if (it.id == business.id) business else it }
            else listOf(business) + current
        }
        return Result.success(business)
    }
}

@Singleton
class MockBookingRepository @Inject constructor(
    mockDataSource: MockDataSource,
    private val authRepository: AuthRepository,
    private val cityRepository: CityRepository,
    private val checkBookingCancellationUseCase: CheckBookingCancellationUseCase
) : BookingRepository {

    private val bookingsFlow = MutableStateFlow(mockDataSource.initialBookings)

    private suspend fun requireAuthenticatedCustomer(): Result<User> {
        val user = authRepository.currentUser.first()
            ?: return Result.failure(IllegalStateException("Please sign in as a Customer to continue."))
        if (user.isLocked || !user.isActive || user.role != UserRole.CUSTOMER) {
            return Result.failure(IllegalStateException("Only active Customer accounts are authorized for this action."))
        }
        return Result.success(user)
    }

    override val bookingUpdates: Flow<Unit> = kotlinx.coroutines.flow.emptyFlow()

    override suspend fun getMyBookings(
        status: BookingStatus?,
        page: Int,
        size: Int
    ): Result<com.zevra.android.domain.model.PagedResult<Booking>> {
        val items = observeBookingsForCurrentUser().first().filter { status == null || it.status == status }
        return Result.success(com.zevra.android.domain.model.PagedResult(items, page, size, items.size.toLong()))
    }

    override suspend fun getBeautySlots(
        businessId: String,
        staffId: String,
        serviceIds: List<String>,
        date: LocalDate
    ): Result<List<com.zevra.android.domain.model.TimeSlotAvailability>> = Result.success(emptyList())

    override suspend fun checkBeautyAvailability(
        businessId: String,
        staffId: String,
        serviceIds: List<String>,
        startAtUtc: String
    ): Result<com.zevra.android.domain.model.AvailabilityCheck> =
        Result.failure(UnsupportedOperationException())

    override suspend fun getFoodDrinkSlots(
        businessId: String,
        diningAreaId: String,
        partySize: Int,
        date: LocalDate
    ): Result<List<com.zevra.android.domain.model.TimeSlotAvailability>> = Result.success(emptyList())

    override fun observeBookingsForCurrentUser(): Flow<List<Booking>> =
        combine(bookingsFlow, authRepository.currentUser) { bookings, user ->
            if (user == null || user.isLocked || !user.isActive || user.role != UserRole.CUSTOMER) {
                emptyList()
            } else {
                bookings.filter { it.customerId == user.id }
                    .sortedByDescending { it.createdAt }
            }
        }

    override suspend fun getBookingsForStaffOnDate(staffId: String, date: LocalDate): List<Booking> =
        bookingsFlow.value.filter {
            it.staffId == staffId &&
                it.date == date &&
                it.status == BookingStatus.CONFIRMED
        }

    override suspend fun getDiningBookingsForAreaOnDate(
        businessId: String,
        diningAreaId: String,
        date: LocalDate
    ): List<Booking> =
        bookingsFlow.value.filter {
            it.businessId == businessId &&
                it.diningAreaId == diningAreaId &&
                it.date == date &&
                it.status == BookingStatus.CONFIRMED
        }

    override suspend fun getBookingHistory(bookingId: String): Result<List<com.zevra.android.domain.model.BookingHistoryEvent>> =
        Result.success(emptyList())

    override suspend fun getBookingById(bookingId: String): Result<Booking> {
        val currentUser = requireAuthenticatedCustomer().getOrElse { return Result.failure(it) }
        val booking = bookingsFlow.value.firstOrNull { it.id == bookingId }
            ?: return Result.failure(IllegalArgumentException("Booking not found."))
        if (booking.customerId != currentUser.id) {
            return Result.failure(IllegalStateException("You do not have permission to view another customer's booking."))
        }
        return Result.success(booking)
    }

    override suspend fun createBeautyBooking(
        business: Business,
        services: List<Service>,
        staff: Staff,
        date: LocalDate,
        startTime: LocalTime,
        specialRequests: String?,
        startAtUtc: String?
    ): Result<Booking> {
        delay(250)
        val currentUser = requireAuthenticatedCustomer().getOrElse { return Result.failure(it) }

        // BR-BUS-005 / BR-BUS-008 / BR-BUS-014
        if (business.status != BusinessStatus.APPROVED || !business.isActive) {
            return Result.failure(IllegalStateException("This business is currently not accepting new bookings."))
        }
        if (business.domainType != DomainType.BEAUTY_WELLNESS) {
            return Result.failure(IllegalArgumentException("Services can only be booked for Beauty businesses."))
        }
        // BR-BEA-002, BR-BEA-004, BR-SRV-004, BR-SRV-006
        if (services.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please select at least one service."))
        }
        if (services.any { it.businessId != business.id || !it.isActive }) {
            return Result.failure(IllegalArgumentException("All selected services must belong to ${business.name} and be active."))
        }
        val totalDuration = services.sumOf { it.durationMinutes }
        if (totalDuration <= 0) {
            return Result.failure(IllegalArgumentException("Total booking duration must be greater than 0 minutes."))
        }

        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        // BR-BEA-009: 30-day advance booking window
        if (date.isBefore(today) || date.isAfter(today.plusDays(GetAvailableTimeSlotsUseCase.MAX_ADVANCE_BOOKING_DAYS))) {
            return Result.failure(IllegalArgumentException("Bookings can only be made up to 30 days in advance."))
        }

        val startDateTime = LocalDateTime.of(date, startTime)
        val endDateTime = startDateTime.plusMinutes(totalDuration.toLong())
        if (!endDateTime.isAfter(startDateTime) || endDateTime.toLocalDate() != date) {
            return Result.failure(IllegalArgumentException("Appointment cannot cross midnight or have a non-positive duration."))
        }
        if (!startDateTime.isAfter(now)) {
            return Result.failure(IllegalArgumentException("Selected start time has already passed."))
        }
        val endTime = endDateTime.toLocalTime()

        // BR-STF-001, BR-STF-004, BR-BEA-005: Active qualified staff belonging to this Business
        if (staff.businessId != business.id || !staff.isAvailable) {
            return Result.failure(IllegalStateException("${staff.name} is unavailable at ${business.name}."))
        }
        val allQualified = services.all { staff.qualifiedServiceIds.contains(it.id) }
        if (!allQualified) {
            return Result.failure(IllegalStateException("${staff.name} is not qualified for all selected services."))
        }

        // BR-BEA-007, BR-AVL-003, BR-AVL-004: Must fall inside same-day Business operating hours & Staff working hours
        val bizHours = business.workingHours.firstOrNull { it.dayOfWeek == date.dayOfWeek }
        if (bizHours == null || bizHours.isClosed || !bizHours.openTime.isBefore(bizHours.closeTime)) {
            return Result.failure(IllegalStateException("${business.name} is closed on the selected date."))
        }
        val bizOpenDateTime = LocalDateTime.of(date, bizHours.openTime)
        val bizCloseDateTime = LocalDateTime.of(date, bizHours.closeTime)
        if (startDateTime.isBefore(bizOpenDateTime) || endDateTime.isAfter(bizCloseDateTime)) {
            return Result.failure(IllegalStateException("Requested appointment falls outside ${business.name}'s operating hours."))
        }

        val staffHours = staff.workingHours.firstOrNull { it.dayOfWeek == date.dayOfWeek }
        if (staffHours == null || staffHours.isDayOff || !staffHours.startTime.isBefore(staffHours.endTime)) {
            return Result.failure(IllegalStateException("${staff.name} is not working on the selected date."))
        }
        val staffStartDateTime = LocalDateTime.of(date, staffHours.startTime)
        val staffEndDateTime = LocalDateTime.of(date, staffHours.endTime)
        if (startDateTime.isBefore(staffStartDateTime) || endDateTime.isAfter(staffEndDateTime)) {
            return Result.failure(IllegalStateException("Requested appointment falls outside ${staff.name}'s working hours."))
        }

        // BR-BEA-008 & BR-AVL-010: Prevent staff double-booking overlap using LocalDateTime
        val overlapping = bookingsFlow.value.any { existing ->
            if (existing.status != BookingStatus.CONFIRMED || existing.staffId != staff.id || existing.date != date) {
                false
            } else {
                val existingStartDateTime = LocalDateTime.of(existing.date, existing.startTime)
                val existingEndDateTime = if (existing.endTime.isAfter(existing.startTime)) {
                    LocalDateTime.of(existing.date, existing.endTime)
                } else {
                    existingStartDateTime.plusMinutes(existing.totalDurationMinutes.toLong())
                }
                existingStartDateTime.isBefore(endDateTime) && existingEndDateTime.isAfter(startDateTime)
            }
        }
        if (overlapping) {
            return Result.failure(IllegalStateException("This time slot was just booked for ${staff.name}. Please choose another time."))
        }

        val resolvedCityName = cityRepository.getCityById(business.cityId)?.name.orEmpty()
        val booking = Booking(
            id = "bk_${UUID.randomUUID().toString().take(8)}",
            bookingCode = "ZV-${(100000..999999).random()}",
            customerId = currentUser.id,
            businessId = business.id,
            businessName = business.name,
            businessImageUrl = business.coverImageUrl,
            businessAddress = business.address,
            businessWard = business.ward,
            businessDistrict = business.district,
            businessCityId = business.cityId,
            businessCityName = resolvedCityName,
            businessCategory = business.categoryName,
            domainType = DomainType.BEAUTY_WELLNESS,
            services = services.map {
                BookingService(
                    serviceId = it.id,
                    serviceName = it.name,
                    durationMinutes = it.durationMinutes,
                    priceVnd = it.priceVnd
                )
            },
            staffId = staff.id,
            staffName = staff.name,
            staffRole = staff.role,
            staffAvatarUrl = staff.avatarUrl,
            date = date,
            startTime = startTime,
            endTime = endTime,
            totalDurationMinutes = totalDuration,
            totalPriceVnd = services.sumOf { it.priceVnd },
            status = BookingStatus.CONFIRMED,
            specialRequests = specialRequests?.takeIf { it.isNotBlank() },
            createdAt = LocalDateTime.now()
        )
        bookingsFlow.update { listOf(booking) + it }
        return Result.success(booking)
    }

    override suspend fun createDiningReservation(
        business: Business,
        guestCount: Int,
        diningArea: DiningArea,
        date: LocalDate,
        startTime: LocalTime,
        specialRequests: String?,
        startAtUtc: String?
    ): Result<Booking> {
        delay(250)
        val currentUser = requireAuthenticatedCustomer().getOrElse { return Result.failure(it) }

        // BR-BUS-005 / BR-BUS-008 / BR-BUS-014
        if (business.status != BusinessStatus.APPROVED || !business.isActive) {
            return Result.failure(IllegalStateException("This venue is currently not accepting reservations."))
        }
        if (business.domainType != DomainType.FOOD_DRINK) {
            return Result.failure(IllegalArgumentException("Table reservations are only available for Food & Drink venues."))
        }
        if (diningArea.businessId != business.id || !diningArea.isAvailable) {
            return Result.failure(IllegalStateException("${diningArea.name} is currently unavailable."))
        }
        if (guestCount < 1) {
            return Result.failure(IllegalArgumentException("Party size must be at least 1 guest."))
        }

        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        // BR-FD-012: 30-day advance booking window
        if (date.isBefore(today) || date.isAfter(today.plusDays(GetAvailableTimeSlotsUseCase.MAX_ADVANCE_BOOKING_DAYS))) {
            return Result.failure(IllegalArgumentException("Reservations can only be made up to 30 days in advance."))
        }

        // BR-FD-015: Fixed 90-minute dining reservation duration using LocalDateTime
        val startDateTime = LocalDateTime.of(date, startTime)
        val endDateTime = startDateTime.plusMinutes(GetAvailableTimeSlotsUseCase.DINING_DURATION_MINUTES)
        if (!endDateTime.isAfter(startDateTime) || endDateTime.toLocalDate() != date) {
            return Result.failure(IllegalArgumentException("Reservation cannot cross midnight."))
        }
        if (!startDateTime.isAfter(now)) {
            return Result.failure(IllegalArgumentException("Selected reservation time has already passed."))
        }
        val endTime = endDateTime.toLocalTime()

        // BR-FD-011 & BR-AVL-003: Within same-day Business operating hours
        val bizHours = business.workingHours.firstOrNull { it.dayOfWeek == date.dayOfWeek }
        if (bizHours == null || bizHours.isClosed || !bizHours.openTime.isBefore(bizHours.closeTime)) {
            return Result.failure(IllegalStateException("${business.name} is closed on the selected date."))
        }
        val bizOpenDateTime = LocalDateTime.of(date, bizHours.openTime)
        val bizCloseDateTime = LocalDateTime.of(date, bizHours.closeTime)
        if (startDateTime.isBefore(bizOpenDateTime) || endDateTime.isAfter(bizCloseDateTime)) {
            return Result.failure(IllegalStateException("Requested time falls outside ${business.name}'s operating hours."))
        }

        // BR-FD-005..010 & BR-BKG-009: Strict table-level allocation (no aggregate fallback; diningTableId must be non-null)
        if (diningArea.tables.isEmpty()) {
            return Result.failure(
                IllegalStateException("${diningArea.name} has no configured dining tables.")
            )
        }
        val qualifyingTables = diningArea.tables
            .filter { it.isActive && it.capacity > 0 && it.capacity >= guestCount }
            .sortedBy { it.capacity }
        if (qualifyingTables.isEmpty()) {
            return Result.failure(
                IllegalArgumentException("No active table in ${diningArea.name} accommodates $guestCount guests.")
            )
        }

        val overlappingBookings = bookingsFlow.value.filter { existing ->
            if (existing.status != BookingStatus.CONFIRMED ||
                existing.businessId != business.id ||
                existing.diningAreaId != diningArea.id ||
                existing.date != date
            ) {
                false
            } else {
                val existingStartDateTime = LocalDateTime.of(existing.date, existing.startTime)
                val existingEndDateTime = if (existing.endTime.isAfter(existing.startTime)) {
                    LocalDateTime.of(existing.date, existing.endTime)
                } else {
                    existingStartDateTime.plusMinutes(existing.totalDurationMinutes.toLong())
                }
                existingStartDateTime.isBefore(endDateTime) && existingEndDateTime.isAfter(startDateTime)
            }
        }

        val occupiedTableIds = overlappingBookings.mapNotNull { it.diningTableId }.toSet()
        val freeTables = qualifyingTables.filter { !occupiedTableIds.contains(it.id) }
        val unassignedOverlapCount = overlappingBookings.count { it.diningTableId == null }
        if (freeTables.size <= unassignedOverlapCount) {
            return Result.failure(
                IllegalStateException("${diningArea.name} has no available table for $guestCount guests at this time slot.")
            )
        }
        val allocatedTableId: String = freeTables.first().id

        val resolvedCityName = cityRepository.getCityById(business.cityId)?.name.orEmpty()
        val booking = Booking(
            id = "bk_${UUID.randomUUID().toString().take(8)}",
            bookingCode = "ZV-${(100000..999999).random()}",
            customerId = currentUser.id,
            businessId = business.id,
            businessName = business.name,
            businessImageUrl = business.coverImageUrl,
            businessAddress = business.address,
            businessWard = business.ward,
            businessDistrict = business.district,
            businessCityId = business.cityId,
            businessCityName = resolvedCityName,
            businessCategory = business.categoryName,
            domainType = DomainType.FOOD_DRINK,
            guestCount = guestCount,
            diningAreaId = diningArea.id,
            diningAreaType = diningArea.type,
            diningAreaName = diningArea.name,
            diningTableId = allocatedTableId,
            date = date,
            startTime = startTime,
            endTime = endTime,
            totalDurationMinutes = GetAvailableTimeSlotsUseCase.DINING_DURATION_MINUTES.toInt(),
            totalPriceVnd = 0L,
            status = BookingStatus.CONFIRMED,
            specialRequests = specialRequests?.takeIf { it.isNotBlank() },
            createdAt = LocalDateTime.now()
        )
        bookingsFlow.update { listOf(booking) + it }
        return Result.success(booking)
    }

    override suspend fun cancelBooking(bookingId: String, reason: String?): Result<Booking> {
        delay(200)
        val currentUser = requireAuthenticatedCustomer().getOrElse { return Result.failure(it) }
        val existing = bookingsFlow.value.firstOrNull { it.id == bookingId }
            ?: return Result.failure(IllegalArgumentException("Booking not found."))
        if (existing.customerId != currentUser.id) {
            return Result.failure(IllegalStateException("You can only cancel your own bookings."))
        }

        return when (val eligibility = checkBookingCancellationUseCase(existing)) {
            is CancellationEligibility.Ineligible -> {
                Result.failure(IllegalStateException(eligibility.reason))
            }
            CancellationEligibility.Eligible -> {
                val cancelled = existing.copy(status = BookingStatus.CANCELLED)
                bookingsFlow.update { list ->
                    list.map { if (it.id == bookingId) cancelled else it }
                }
                Result.success(cancelled)
            }
        }
    }
}

@Singleton
class MockFavoriteRepository @Inject constructor(
    private val mockDataSource: MockDataSource
) : FavoriteRepository {

    private val favoritesByUser = MutableStateFlow(mockDataSource.initialFavoritesByUser)

    override fun observeFavoriteBusinessIds(userId: String): Flow<Set<String>> =
        favoritesByUser.map { it[userId].orEmpty() }

    override suspend fun getFavoriteBusinesses(page: Int, size: Int): Result<com.zevra.android.domain.model.PagedResult<Business>> =
        Result.success(com.zevra.android.domain.model.PagedResult(emptyList(), page, size, 0L))

    override suspend fun refreshFavorites(): Result<Set<String>> = Result.success(emptySet())

    override suspend fun isFavorite(businessId: String): Result<Boolean> = Result.success(false)

    override suspend fun addFavorite(businessId: String): Result<Boolean> = Result.success(true)

    override suspend fun toggleFavorite(userId: String, businessId: String): Result<Boolean> {
        val businessExists = mockDataSource.businesses.any {
            it.id == businessId && it.status == BusinessStatus.APPROVED && it.isActive
        }
        var isNowFavorite = false
        favoritesByUser.update { map ->
            val current = map[userId].orEmpty()
            val updated = if (current.contains(businessId)) {
                isNowFavorite = false
                current - businessId
            } else if (businessExists) {
                isNowFavorite = true
                current + businessId
            } else {
                isNowFavorite = false
                current
            }
            map + (userId to updated)
        }
        return Result.success(isNowFavorite)
    }

    override suspend fun removeFavorite(userId: String, businessId: String): Result<Boolean> {
        favoritesByUser.update { map ->
            val current = map[userId].orEmpty()
            map + (userId to (current - businessId))
        }
        return Result.success(false)
    }
}

@Singleton
class MockReviewRepository @Inject constructor(
    mockDataSource: MockDataSource,
    private val authRepository: AuthRepository,
    private val bookingRepository: BookingRepository
) : ReviewRepository {

    private val reviewsFlow = MutableStateFlow(mockDataSource.initialReviews)

    override suspend fun getBusinessReviews(
        businessId: String,
        page: Int,
        size: Int
    ): Result<com.zevra.android.domain.model.PagedResult<Review>> {
        val items = reviewsFlow.value.filter { it.businessId == businessId }
        return Result.success(com.zevra.android.domain.model.PagedResult(items, page, size, items.size.toLong()))
    }

    override fun observeReviewsForBusiness(businessId: String): Flow<List<Review>> =
        reviewsFlow.map { list ->
            list.filter { it.businessId == businessId }.sortedByDescending { it.date }
        }

    override fun observeReviewsByCurrentUser(): Flow<List<Review>> =
        combine(reviewsFlow, authRepository.currentUser) { list, user ->
            if (user == null || user.isLocked || !user.isActive || user.role != UserRole.CUSTOMER) {
                emptyList()
            } else {
                list.filter { it.userId == user.id }.sortedByDescending { it.date }
            }
        }

    override suspend fun submitReview(
        bookingId: String,
        businessId: String,
        businessName: String,
        rating: Double,
        comment: String
    ): Result<Review> {
        delay(200)
        val currentUser = authRepository.currentUser.first()
            ?: return Result.failure(IllegalStateException("Please sign in as a Customer to submit a review."))
        if (currentUser.isLocked || !currentUser.isActive || currentUser.role != UserRole.CUSTOMER) {
            return Result.failure(IllegalStateException("Only active Customer accounts can submit reviews."))
        }

        // BR-REV-001..004 & BR-DAT-001 enforcement (no undocumented mandatory comment length restriction)
        val booking = bookingRepository.getBookingById(bookingId).getOrElse {
            return Result.failure(it)
        }
        if (booking.customerId != currentUser.id) {
            return Result.failure(IllegalStateException("You can only review your own bookings."))
        }
        if (booking.businessId != businessId) {
            return Result.failure(IllegalArgumentException("Booking does not match the selected business."))
        }
        if (booking.status != BookingStatus.COMPLETED) {
            return Result.failure(IllegalStateException("You can only submit a review after your booking is completed."))
        }
        if (reviewsFlow.value.any { it.bookingId == bookingId }) {
            return Result.failure(IllegalStateException("You have already submitted a review for this booking."))
        }

        val review = Review(
            id = "rev_${UUID.randomUUID().toString().take(8)}",
            bookingId = bookingId,
            businessId = businessId,
            businessName = businessName,
            userId = currentUser.id,
            userName = currentUser.fullName,
            userAvatarUrl = currentUser.avatarUrl,
            rating = rating.coerceIn(1.0, 5.0),
            comment = comment.trim(),
            date = LocalDate.now()
        )
        reviewsFlow.update { listOf(review) + it }
        return Result.success(review)
    }
}

@Singleton
class MockSettingsRepository @Inject constructor(
    private val preferencesDataStore: UserPreferencesDataStore,
    private val mockDataSource: MockDataSource
) : SettingsRepository {

    override val settings: Flow<UserSettings> = preferencesDataStore.settings

    private val notificationsFlow = MutableStateFlow(mockDataSource.initialNotifications)
    override val notifications: Flow<List<AppNotification>> = notificationsFlow

    override suspend fun updateSettings(transform: (UserSettings) -> UserSettings) {
        val current = preferencesDataStore.settings.first()
        preferencesDataStore.saveSettings(transform(current))
    }

    override suspend fun markAllNotificationsRead() {
        notificationsFlow.update { list -> list.map { it.copy(isUnread = false) } }
    }

    override fun getFaqItems(): List<FaqItem> = mockDataSource.faqItems
}
