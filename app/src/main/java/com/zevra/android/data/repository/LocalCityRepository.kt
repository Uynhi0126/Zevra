package com.zevra.android.data.repository

import com.zevra.android.data.local.datastore.UserPreferencesDataStore
import com.zevra.android.domain.model.City
import com.zevra.android.domain.repository.CityRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalCityRepository @Inject constructor(
    private val preferencesDataStore: UserPreferencesDataStore
) : CityRepository {

    companion object {
        const val ALL_PROVINCES_CITY_ID = 0
        val SUPPORTED_PROVINCES = listOf(
            City(id = ALL_PROVINCES_CITY_ID, name = "Tất cả khu vực", code = "ALL", countryCode = "VN", isActive = true),
            City(id = 1, name = "TP. Hồ Chí Minh", code = "HCM", countryCode = "VN", isActive = true),
            City(id = 2, name = "Hà Nội", code = "HAN", countryCode = "VN", isActive = true),
            City(id = 3, name = "Đà Nẵng", code = "DAD", countryCode = "VN", isActive = true),
            City(id = 4, name = "Nha Trang", code = "NHA", countryCode = "VN", isActive = true)
        )
    }

    private val citiesFlow = MutableStateFlow(SUPPORTED_PROVINCES)

    override val preferredCityId: Flow<Int> = preferencesDataStore.preferredCityId

    override fun observeCities(): Flow<List<City>> = citiesFlow.asStateFlow()

    override suspend fun getCities(): List<City> = citiesFlow.value

    override suspend fun getCityById(cityId: Int): City? =
        citiesFlow.value.firstOrNull { it.id == cityId }

    override suspend fun setPreferredCity(cityId: Int) {
        if (citiesFlow.value.any { it.id == cityId && it.isActive }) {
            preferencesDataStore.setPreferredCityId(cityId)
        }
    }

    override suspend fun setCityActive(cityId: Int, isActive: Boolean) {
        citiesFlow.value = citiesFlow.value.map {
            if (it.id == cityId) it.copy(isActive = isActive) else it
        }
    }
}
