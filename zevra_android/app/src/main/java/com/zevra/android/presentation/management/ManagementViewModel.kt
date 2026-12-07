package com.zevra.android.presentation.management

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zevra.android.domain.model.Booking
import com.zevra.android.domain.model.Business
import com.zevra.android.domain.model.Category
import com.zevra.android.domain.model.City
import com.zevra.android.domain.model.DomainType
import com.zevra.android.domain.model.WorkingHour
import com.zevra.android.domain.repository.BusinessRepository
import com.zevra.android.domain.repository.CityRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalTime
import java.util.UUID
import javax.inject.Inject

data class ManagementUiState(
    val cities: List<City> = emptyList(),
    val categories: List<Category> = emptyList(),
    val allBusinesses: List<Business> = emptyList(),
    val allBookings: List<Booking> = emptyList(),
    val providerCityFilterId: Int? = null,
    val adminCityFilterId: Int? = null,
    val feedbackMessage: String? = null
) {
    val providerBusinesses: List<Business>
        get() = if (providerCityFilterId == null) {
            allBusinesses
        } else {
            allBusinesses.filter { it.cityId == providerCityFilterId }
        }

    val adminFilteredBusinesses: List<Business>
        get() = if (adminCityFilterId == null) {
            allBusinesses
        } else {
            allBusinesses.filter { it.cityId == adminCityFilterId }
        }

    val adminFilteredBookings: List<Booking>
        get() = if (adminCityFilterId == null) {
            allBookings
        } else {
            allBookings.filter { it.businessCityId == adminCityFilterId }
        }

    val businessCountByCityId: Map<Int, Int>
        get() = allBusinesses.groupingBy { it.cityId }.eachCount()

    fun cityNameFor(cityId: Int): String {
        return cities.firstOrNull { it.id == cityId }?.name ?: "City #$cityId"
    }
}

@HiltViewModel
class ManagementViewModel @Inject constructor(
    private val cityRepository: CityRepository,
    private val businessRepository: BusinessRepository
) : ViewModel() {

    private val providerCityFilterFlow = MutableStateFlow<Int?>(null)
    private val adminCityFilterFlow = MutableStateFlow<Int?>(null)
    private val feedbackFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ManagementUiState> = combine(
        cityRepository.observeCities(),
        businessRepository.observeCategories(),
        businessRepository.observeAllBusinesses(),
        providerCityFilterFlow,
        adminCityFilterFlow,
        feedbackFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val cities = values[0] as List<City>
        @Suppress("UNCHECKED_CAST")
        val categories = values[1] as List<Category>
        @Suppress("UNCHECKED_CAST")
        val businesses = values[2] as List<Business>
        val providerFilter = values[3] as Int?
        val adminFilter = values[4] as Int?
        val feedback = values[5] as String?

        ManagementUiState(
            cities = cities,
            categories = categories,
            allBusinesses = businesses,
            allBookings = emptyList(),
            providerCityFilterId = providerFilter,
            adminCityFilterId = adminFilter,
            feedbackMessage = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ManagementUiState()
    )

    fun setProviderCityFilter(cityId: Int?) {
        providerCityFilterFlow.value = cityId
    }

    fun setAdminCityFilter(cityId: Int?) {
        adminCityFilterFlow.value = cityId
    }

    fun clearFeedback() {
        feedbackFlow.value = null
    }

    fun saveBusiness(
        existing: Business?,
        name: String,
        tagline: String,
        domainType: DomainType,
        category: Category,
        cityId: Int,
        address: String,
        district: String,
        ward: String,
        phone: String,
        description: String,
        latitudeInput: String,
        longitudeInput: String
    ) {
        val (defaultLat, defaultLng) = defaultCoordinatesForCity(cityId)
        val lat = latitudeInput.toDoubleOrNull() ?: existing?.latitude ?: defaultLat
        val lng = longitudeInput.toDoubleOrNull() ?: existing?.longitude ?: defaultLng

        val business = if (existing != null) {
            existing.copy(
                name = name.trim(),
                tagline = tagline.trim().ifBlank { existing.tagline },
                domainType = domainType,
                categoryId = category.id,
                categoryName = category.name,
                cityId = cityId,
                address = address.trim(),
                district = district.trim(),
                ward = ward.trim(),
                phone = phone.trim().ifBlank { existing.phone },
                description = description.trim().ifBlank { existing.description },
                latitude = lat,
                longitude = lng
            )
        } else {
            val defaultCover = if (domainType == DomainType.BEAUTY_WELLNESS) {
                "https://images.unsplash.com/photo-1540555700478-4be289fbecef?auto=format&fit=crop&w=900&q=80"
            } else {
                "https://images.unsplash.com/photo-1517248135467-4c7edcad34c4?auto=format&fit=crop&w=900&q=80"
            }
            Business(
                id = "biz_${UUID.randomUUID().toString().take(8)}",
                providerId = "prov_current",
                name = name.trim(),
                tagline = tagline.trim().ifBlank { "Curated local experience" },
                domainType = domainType,
                categoryId = category.id,
                categoryName = category.name,
                cityId = cityId,
                address = address.trim(),
                ward = ward.trim(),
                district = district.trim(),
                latitude = lat,
                longitude = lng,
                rating = 4.8,
                reviewCount = 1,
                priceTier = "₫₫₫",
                startingPriceVnd = 350_000L,
                coverImageUrl = defaultCover,
                galleryImages = listOf(defaultCover),
                description = description.trim().ifBlank {
                    "Newly registered Zevra partner venue offering curated appointments and hospitality."
                },
                phone = phone.trim().ifBlank { "+84 28 3800 9900" },
                workingHours = DayOfWeek.entries.map { day ->
                    WorkingHour(
                        dayOfWeek = day,
                        openTime = LocalTime.of(9, 0),
                        closeTime = LocalTime.of(21, 0),
                        isClosed = false
                    )
                },
                isPopular = false,
                isRecommended = true
            )
        }

        viewModelScope.launch {
            businessRepository.createOrUpdateBusiness(business)
                .onSuccess {
                    feedbackFlow.value = if (existing == null) {
                        "Đã thêm ${it.name} tại ${uiState.value.cityNameFor(it.cityId)}."
                    } else {
                        "Đã cập nhật ${it.name} (${uiState.value.cityNameFor(it.cityId)})."
                    }
                }
                .onFailure {
                    feedbackFlow.value = it.message ?: "Không thể lưu thông tin cơ sở."
                }
        }
    }

    fun toggleCityActive(city: City) {
        viewModelScope.launch {
            val nextState = !city.isActive
            cityRepository.setCityActive(city.id, nextState)
            feedbackFlow.value = if (nextState) {
                "Đã kích hoạt ${city.name} trên hệ thống tìm kiếm khách hàng."
            } else {
                "Đã tạm dừng ${city.name} khỏi hệ thống tìm kiếm khách hàng."
            }
        }
    }

    fun cancelBookingAsAdmin(bookingId: String) {
        feedbackFlow.value = "Tính năng hủy lịch quyền Admin được thực hiện tại Cổng quản trị Zevra Web (mã lịch $bookingId)."
    }

    private fun defaultCoordinatesForCity(cityId: Int): Pair<Double, Double> {
        return when (cityId) {
            2 -> 21.0285 to 105.8542
            3 -> 16.0544 to 108.2022
            4 -> 12.2388 to 109.1967
            5 -> 10.0452 to 105.7469
            6 -> 20.8449 to 106.6881
            else -> 10.7769 to 106.7032
        }
    }
}
