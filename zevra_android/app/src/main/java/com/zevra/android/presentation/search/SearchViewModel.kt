package com.zevra.android.presentation.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zevra.android.domain.model.Business
import com.zevra.android.domain.model.Category
import com.zevra.android.domain.model.City
import com.zevra.android.domain.model.DomainType
import com.zevra.android.domain.model.SearchFilter
import com.zevra.android.domain.model.Service
import com.zevra.android.domain.model.SortOption
import com.zevra.android.domain.repository.AuthRepository
import com.zevra.android.domain.repository.BusinessRepository
import com.zevra.android.domain.repository.CityRepository
import com.zevra.android.domain.repository.FavoriteRepository
import com.zevra.android.domain.usecase.CalculateDistanceKmUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ServiceSearchResult(
    val business: Business,
    val service: Service
)

data class BusinessSearchResult(
    val business: Business,
    val distanceKm: Double?
)

data class SearchUiState(
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val query: String = "",
    val filter: SearchFilter = SearchFilter(),
    val selectedCity: City = City(0, "Tất cả khu vực", "ALL", "VN", true),
    val categories: List<Category> = emptyList(),
    val availableDistricts: List<String> = emptyList(),
    val availableWards: List<String> = emptyList(),
    val wardsByDistrict: Map<String, List<String>> = emptyMap(),
    val serviceResults: List<ServiceSearchResult> = emptyList(),
    val businessResults: List<BusinessSearchResult> = emptyList(),
    val totalResults: Long = 0L,
    val currentPage: Int = 0,
    val hasMore: Boolean = false,
    val selectedServiceIdsByBusiness: Map<String, Set<String>> = emptyMap(),
    val favoriteIds: Set<String> = emptySet(),
    val simulatedUserLat: Double? = null,
    val simulatedUserLng: Double? = null,
    val suggestions: List<String> = listOf(
        "Hair Salon",
        "Nail",
        "Spa / Skincare",
        "Makeup",
        "Restaurant",
        "Cafe",
        "Beverage / Tea",
        "Dessert / Bakery"
    )
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val cityRepository: CityRepository,
    private val businessRepository: BusinessRepository,
    private val favoriteRepository: FavoriteRepository,
    private val calculateDistanceKmUseCase: CalculateDistanceKmUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var rawBusinesses: List<Business> = emptyList()
    private var searchJob: Job? = null

    init {
        loadCategories()
        observeFavorites()
        observeCity()
    }

    private fun loadCategories() {
        viewModelScope.launch {
            businessRepository.getCategories().onSuccess { categories ->
                _uiState.update { it.copy(categories = categories) }
            }
        }
    }

    private fun observeFavorites() {
        viewModelScope.launch {
            favoriteRepository.observeFavoriteBusinessIds("").collect { favs ->
                _uiState.update { it.copy(favoriteIds = favs) }
            }
        }
    }

    private fun observeCity() {
        viewModelScope.launch {
            combine(
                cityRepository.preferredCityId,
                cityRepository.observeCities()
            ) { cityId, cities ->
                cities.firstOrNull { it.id == cityId } ?: cities.first()
            }.distinctUntilChanged().collect { city ->
                _uiState.update {
                    it.copy(
                        selectedCity = city,
                        filter = it.filter.copy(district = null, ward = null)
                    )
                }
                triggerSearch(reset = true, debounceMs = 0L)
            }
        }
    }

    fun applyInitialFilter(domainType: DomainType?, categoryId: String?) {
        _uiState.update {
            it.copy(filter = it.filter.copy(domainType = domainType, categoryId = categoryId))
        }
        triggerSearch(reset = true, debounceMs = 0L)
    }

    fun onQueryChange(value: String) {
        _uiState.update { it.copy(query = value) }
        triggerSearch(reset = true, debounceMs = 250L)
    }

    fun onDomainFilterSelect(domainType: DomainType?) {
        _uiState.update { current ->
            val resetCat = if (current.filter.domainType != domainType) null else current.filter.categoryId
            current.copy(filter = current.filter.copy(domainType = domainType, categoryId = resetCat))
        }
        triggerSearch(reset = true, debounceMs = 0L)
    }

    fun applyFilter(newFilter: SearchFilter) {
        _uiState.update { it.copy(filter = newFilter) }
        triggerSearch(reset = true, debounceMs = 0L)
    }

    fun resetFilter() = clearFilters()

    fun clearFilters() {
        _uiState.update { it.copy(filter = SearchFilter()) }
        triggerSearch(reset = true, debounceMs = 0L)
    }

    fun clearDistrictFilter() {
        _uiState.update { it.copy(filter = it.filter.copy(district = null, ward = null)) }
        publishFilteredResults(_uiState.value.totalResults, _uiState.value.currentPage, _uiState.value.hasMore)
    }

    fun clearWardFilter() {
        _uiState.update { it.copy(filter = it.filter.copy(ward = null)) }
        publishFilteredResults(_uiState.value.totalResults, _uiState.value.currentPage, _uiState.value.hasMore)
    }

    fun clearDomainFilter() {
        _uiState.update { it.copy(filter = it.filter.copy(domainType = null, categoryId = null)) }
        triggerSearch(reset = true, debounceMs = 0L)
    }

    fun clearCategoryFilter() {
        _uiState.update { it.copy(filter = it.filter.copy(categoryId = null)) }
        triggerSearch(reset = true, debounceMs = 0L)
    }

    fun clearPriceFilter() {
        _uiState.update { it.copy(filter = it.filter.copy(priceTier = null)) }
        publishFilteredResults(_uiState.value.totalResults, _uiState.value.currentPage, _uiState.value.hasMore)
    }

    fun clearRatingFilter() {
        _uiState.update { it.copy(filter = it.filter.copy(minRating = 0.0)) }
        publishFilteredResults(_uiState.value.totalResults, _uiState.value.currentPage, _uiState.value.hasMore)
    }

    fun clearDistanceFilter() {
        _uiState.update { it.copy(filter = it.filter.copy(maxDistanceKm = null)) }
        publishFilteredResults(_uiState.value.totalResults, _uiState.value.currentPage, _uiState.value.hasMore)
    }

    fun resetSortOption() {
        _uiState.update { it.copy(filter = it.filter.copy(sortOption = SortOption.RECOMMENDED)) }
        publishFilteredResults(_uiState.value.totalResults, _uiState.value.currentPage, _uiState.value.hasMore)
    }

    fun retry() {
        triggerSearch(reset = true, debounceMs = 0L)
    }

    fun loadMore() {
        val state = _uiState.value
        if (state.isLoading || state.isLoadingMore || !state.hasMore) return
        triggerSearch(reset = false, debounceMs = 0L)
    }

    private fun triggerSearch(reset: Boolean, debounceMs: Long) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (debounceMs > 0) delay(debounceMs)
            val state = _uiState.value
            val nextPage = if (reset) 0 else state.currentPage + 1
            val provinceParam = if (state.selectedCity.id == 0) null else state.selectedCity.name

            _uiState.update {
                if (reset) it.copy(isLoading = true, errorMessage = null)
                else it.copy(isLoadingMore = true, errorMessage = null)
            }

            businessRepository.getBusinessesPage(
                provinceName = provinceParam,
                domainType = state.filter.domainType,
                categoryId = state.filter.categoryId,
                query = state.query,
                page = nextPage,
                size = 20
            ).onSuccess { page ->
                rawBusinesses = if (reset) {
                    page.items
                } else {
                    (rawBusinesses + page.items).distinctBy { it.id }
                }
                publishFilteredResults(
                    total = page.total,
                    page = page.page,
                    hasMore = page.hasMore
                )
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        errorMessage = err.message ?: "Không thể tìm kiếm cơ sở. Vui lòng thử lại."
                    )
                }
            }
        }
    }

    private fun publishFilteredResults(total: Long, page: Int, hasMore: Boolean) {
        val state = _uiState.value
        val filter = state.filter
        val (refLat, refLng) = cityReferenceCoords(state.selectedCity.id)

        val districts = rawBusinesses.map { it.district.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .sorted()

        val wardsMap = rawBusinesses
            .filter { it.ward.isNotBlank() && it.district.isNotBlank() }
            .groupBy { it.district.trim() }
            .mapValues { (_, list) -> list.map { it.ward.trim() }.distinct().sorted() }

        val wardsForSelectedDistrict = if (filter.district != null) {
            wardsMap[filter.district].orEmpty()
        } else {
            rawBusinesses.map { it.ward.trim() }.filter { it.isNotBlank() }.distinct().sorted()
        }

        val mapped = rawBusinesses.map { biz ->
            val distance = if (biz.latitude != 0.0 || biz.longitude != 0.0) {
                calculateDistanceKmUseCase(refLat, refLng, biz.latitude, biz.longitude)
            } else {
                null
            }
            BusinessSearchResult(biz, distance)
        }.filter { (biz, distance) ->
            val matchesDistrict = filter.district == null || biz.district.equals(filter.district, ignoreCase = true)
            val matchesWard = filter.ward == null || biz.ward.equals(filter.ward, ignoreCase = true)
            val matchesRating = biz.rating >= filter.minRating
            val matchesDistance = filter.maxDistanceKm == null || distance == null || distance <= filter.maxDistanceKm
            matchesDistrict && matchesWard && matchesRating && matchesDistance
        }

        val sorted = when (filter.sortOption) {
            SortOption.RECOMMENDED -> mapped.sortedWith(
                compareBy<BusinessSearchResult> { it.business.isDemo }
                    .thenByDescending { it.business.rating }
            )
            SortOption.HIGHEST_RATED -> mapped.sortedByDescending { it.business.rating }
            SortOption.PRICE_LOW_TO_HIGH -> mapped.sortedBy { it.business.startingPriceVnd }
            SortOption.PRICE_HIGH_TO_LOW -> mapped.sortedByDescending { it.business.startingPriceVnd }
            SortOption.NEAREST -> mapped.sortedBy { it.distanceKm ?: Double.MAX_VALUE }
        }

        _uiState.update {
            it.copy(
                isLoading = false,
                isLoadingMore = false,
                errorMessage = null,
                availableDistricts = districts,
                availableWards = wardsForSelectedDistrict,
                wardsByDistrict = wardsMap,
                businessResults = sorted,
                serviceResults = emptyList(),
                totalResults = total,
                currentPage = page,
                hasMore = hasMore,
                simulatedUserLat = refLat,
                simulatedUserLng = refLng
            )
        }
    }

    private fun cityReferenceCoords(cityId: Int): Pair<Double?, Double?> {
        return when (cityId) {
            1 -> 10.7769 to 106.7032
            2 -> 21.0285 to 105.8542
            3 -> 16.0544 to 108.2022
            4 -> 12.2388 to 109.1967
            else -> null to null
        }
    }

    fun toggleServiceSelection(businessId: String, serviceId: String) {
        _uiState.update { state ->
            val currentMap = state.selectedServiceIdsByBusiness.toMutableMap()
            val currentSet = currentMap[businessId].orEmpty()
            val updated = if (currentSet.contains(serviceId)) currentSet - serviceId else currentSet + serviceId
            if (updated.isEmpty()) currentMap.remove(businessId) else currentMap[businessId] = updated
            state.copy(selectedServiceIdsByBusiness = currentMap)
        }
    }

    fun toggleFavorite(businessId: String) {
        viewModelScope.launch {
            val user = authRepository.currentUser.first() ?: return@launch
            favoriteRepository.toggleFavorite(user.id, businessId)
        }
    }

    fun setCoordinatesEnabled(enabled: Boolean) {
        publishFilteredResults(_uiState.value.totalResults, _uiState.value.currentPage, _uiState.value.hasMore)
    }

    fun toggleCoordinatesAvailability(enabled: Boolean = true) {
        publishFilteredResults(_uiState.value.totalResults, _uiState.value.currentPage, _uiState.value.hasMore)
    }
}
