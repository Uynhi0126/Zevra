package com.zevra.android.presentation.location

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zevra.android.domain.model.City
import com.zevra.android.domain.repository.CityRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LocationUiState(
    val isLoading: Boolean = true,
    val allCities: List<City> = emptyList(),
    val activeCities: List<City> = emptyList(),
    val currentPreferredCityId: Int = 1,
    val selectedCityId: Int = 1,
    val searchQuery: String = "",
    val isSaving: Boolean = false
) {
    val currentPreferredCity: City?
        get() = allCities.firstOrNull { it.id == currentPreferredCityId }

    val filteredCities: List<City>
        get() {
            val q = searchQuery.trim().lowercase()
            return if (q.isEmpty()) activeCities
            else activeCities.filter {
                it.name.lowercase().contains(q) || it.code.lowercase().contains(q)
            }
        }
}

@HiltViewModel
class LocationViewModel @Inject constructor(
    private val cityRepository: CityRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LocationUiState())
    val uiState: StateFlow<LocationUiState> = _uiState.asStateFlow()

    init {
        observeCities()
    }

    private fun observeCities() {
        viewModelScope.launch {
            combine(
                cityRepository.observeCities(),
                cityRepository.preferredCityId
            ) { cities, preferredId ->
                cities to preferredId
            }.collect { (cities, preferredId) ->
                val active = cities.filter { it.isActive }
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        allCities = cities,
                        activeCities = active,
                        currentPreferredCityId = preferredId,
                        selectedCityId = if (state.isLoading) preferredId else state.selectedCityId
                    )
                }
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun selectCity(cityId: Int) {
        _uiState.update { it.copy(selectedCityId = cityId) }
    }

    fun selectAndSaveCity(cityId: Int, onSaved: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(selectedCityId = cityId, isSaving = true) }
            cityRepository.setPreferredCity(cityId)
            _uiState.update { it.copy(isSaving = false, currentPreferredCityId = cityId) }
            onSaved()
        }
    }

    fun savePreferredCity(onSaved: () -> Unit) {
        val targetCityId = _uiState.value.selectedCityId
        selectAndSaveCity(targetCityId, onSaved)
    }
}
