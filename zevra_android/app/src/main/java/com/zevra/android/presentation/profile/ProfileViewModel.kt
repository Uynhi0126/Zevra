package com.zevra.android.presentation.profile

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zevra.android.domain.model.City
import com.zevra.android.domain.model.User
import com.zevra.android.domain.repository.AuthRepository
import com.zevra.android.domain.repository.BookingRepository
import com.zevra.android.domain.repository.CityRepository
import com.zevra.android.domain.repository.FavoriteRepository
import com.zevra.android.domain.repository.ReviewRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ProfileUiState(
    val user: User? = null,
    val preferredCity: City? = null,
    val bookingCount: Int = 0,
    val favoriteCount: Int = 0,
    val reviewCount: Int = 0,
    // Edit profile state
    val fullNameInput: String = "",
    val emailInput: String = "",
    val phoneInput: String = "",
    val avatarUrlInput: String = "",
    val fullNameError: String? = null,
    val emailError: String? = null,
    val phoneError: String? = null,
    val isSaving: Boolean = false,
    val saveError: String? = null,
    val saveSuccess: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val cityRepository: CityRepository,
    private val bookingRepository: BookingRepository,
    private val favoriteRepository: FavoriteRepository,
    private val reviewRepository: ReviewRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    init {
        observeProfileStats()
    }

    private fun observeProfileStats() {
        viewModelScope.launch {
            val favoritesFlow = authRepository.currentUser.flatMapLatest { user ->
                if (user == null) flowOf(emptySet())
                else favoriteRepository.observeFavoriteBusinessIds(user.id)
            }
            val reviewsFlow = authRepository.currentUser.flatMapLatest { user ->
                if (user == null) flowOf(emptyList())
                else reviewRepository.observeReviewsByCurrentUser()
            }

            launch {
                authRepository.currentUser.collect { user ->
                    if (user != null) {
                        val bookingCount = bookingRepository.getMyBookings(page = 0, size = 1)
                            .getOrNull()?.total?.toInt() ?: 0
                        favoriteRepository.refreshFavorites()
                        _uiState.update { it.copy(bookingCount = bookingCount) }
                    } else {
                        _uiState.update { it.copy(bookingCount = 0) }
                    }
                }
            }

            launch {
                bookingRepository.bookingUpdates.collect {
                    val bookingCount = bookingRepository.getMyBookings(page = 0, size = 1)
                        .getOrNull()?.total?.toInt()
                    if (bookingCount != null) {
                        _uiState.update { it.copy(bookingCount = bookingCount) }
                    }
                }
            }

            combine(
                authRepository.currentUser,
                cityRepository.preferredCityId,
                cityRepository.observeCities(),
                favoritesFlow,
                reviewsFlow
            ) { values ->
                val user = values[0] as User?
                val cityId = values[1] as Int
                @Suppress("UNCHECKED_CAST")
                val cities = values[2] as List<City>
                @Suppress("UNCHECKED_CAST")
                val favorites = values[3] as Set<*>
                @Suppress("UNCHECKED_CAST")
                val reviews = values[4] as List<*>

                val city = cities.firstOrNull { it.id == cityId }
                _uiState.update { state ->
                    state.copy(
                        user = user,
                        preferredCity = city,
                        favoriteCount = favorites.size,
                        reviewCount = reviews.size,
                        fullNameInput = if (state.fullNameInput.isEmpty() && user != null) user.fullName else state.fullNameInput,
                        emailInput = if (state.emailInput.isEmpty() && user != null) user.email else state.emailInput,
                        phoneInput = if (state.phoneInput.isEmpty() && user != null) user.phone else state.phoneInput,
                        avatarUrlInput = if (state.avatarUrlInput.isEmpty() && user != null) user.avatarUrl else state.avatarUrlInput
                    )
                }
            }.collect { }
        }
    }

    fun prepareEditForm() {
        viewModelScope.launch {
            val user = authRepository.currentUser.first() ?: return@launch
            _uiState.update {
                it.copy(
                    fullNameInput = user.fullName,
                    emailInput = user.email,
                    phoneInput = user.phone,
                    avatarUrlInput = user.avatarUrl,
                    fullNameError = null,
                    emailError = null,
                    phoneError = null,
                    saveError = null,
                    saveSuccess = false
                )
            }
        }
    }

    fun onFullNameChange(value: String) {
        _uiState.update { it.copy(fullNameInput = value, fullNameError = null, saveError = null, saveSuccess = false) }
    }

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(emailInput = value, emailError = null, saveError = null, saveSuccess = false) }
    }

    fun onPhoneChange(value: String) {
        _uiState.update { it.copy(phoneInput = value, phoneError = null, saveError = null, saveSuccess = false) }
    }

    fun onAvatarSelected(url: String) {
        _uiState.update { it.copy(avatarUrlInput = url, saveSuccess = false) }
    }

    fun saveProfile(onSaved: () -> Unit) {
        val state = _uiState.value
        val nameErr = if (state.fullNameInput.trim().length < 2) "Vui lòng nhập họ và tên" else null
        val emailTrimmed = state.emailInput.trim()
        val emailErr = when {
            emailTrimmed.isEmpty() -> "Email không được để trống"
            !Patterns.EMAIL_ADDRESS.matcher(emailTrimmed).matches() -> "Email không hợp lệ"
            else -> null
        }
        val phoneErr = if (state.phoneInput.trim().length < 9) "Vui lòng nhập số điện thoại Việt Nam hợp lệ" else null

        if (nameErr != null || emailErr != null || phoneErr != null) {
            _uiState.update {
                it.copy(
                    fullNameError = nameErr,
                    emailError = emailErr,
                    phoneError = phoneErr
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, saveError = null) }
            authRepository.updateProfile(
                fullName = state.fullNameInput,
                email = state.emailInput,
                phone = state.phoneInput,
                avatarUrl = state.avatarUrlInput
            ).onSuccess {
                _uiState.update { it.copy(isSaving = false, saveSuccess = true) }
                onSaved()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        saveError = err.message ?: "Không thể cập nhật hồ sơ. Vui lòng thử lại."
                    )
                }
            }
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            authRepository.logout()
            onLoggedOut()
        }
    }
}
