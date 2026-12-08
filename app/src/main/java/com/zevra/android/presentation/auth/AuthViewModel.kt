package com.zevra.android.presentation.auth

import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zevra.android.domain.model.User
import com.zevra.android.domain.repository.AuthRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class SplashDestination {
    PENDING,
    LOGIN,
    HOME
}

data class AuthUiState(
    val splashDestination: SplashDestination = SplashDestination.PENDING,
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val emailError: String? = null,
    val passwordError: String? = null,
    // Register fields
    val fullName: String = "",
    val phone: String = "",
    val confirmPassword: String = "",
    val confirmPasswordVisible: Boolean = false,
    val acceptedTerms: Boolean = false,
    val fullNameError: String? = null,
    val phoneError: String? = null,
    val confirmPasswordError: String? = null,
    val termsError: String? = null,
    // Shared status
    val isLoading: Boolean = false,
    val errorBanner: String? = null,
    val infoBanner: String? = null,
    val authenticatedUser: User? = null,
    // Eye logo single-blink lifecycle on Login & Register screens
    val hasCompletedLoginBlink: Boolean = false,
    val shouldTriggerLoginBlink: Boolean = false,
    val hasCompletedRegisterBlink: Boolean = false,
    val shouldTriggerRegisterBlink: Boolean = false
)

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            delay(1300)
            val user = authRepository.restoreSession().getOrNull()
            _uiState.update {
                it.copy(
                    splashDestination = if (user != null) SplashDestination.HOME else SplashDestination.LOGIN,
                    authenticatedUser = user
                )
            }
        }
    }

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value, emailError = null, errorBanner = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, passwordError = null, errorBanner = null) }
    }

    fun onTogglePasswordVisibility() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun onFullNameChange(value: String) {
        _uiState.update { it.copy(fullName = value, fullNameError = null, errorBanner = null) }
    }

    fun onPhoneChange(value: String) {
        _uiState.update { it.copy(phone = value, phoneError = null, errorBanner = null) }
    }

    fun onConfirmPasswordChange(value: String) {
        _uiState.update { it.copy(confirmPassword = value, confirmPasswordError = null, errorBanner = null) }
    }

    fun onToggleConfirmPasswordVisibility() {
        _uiState.update { it.copy(confirmPasswordVisible = !it.confirmPasswordVisible) }
    }

    fun onTermsToggle(checked: Boolean) {
        _uiState.update { it.copy(acceptedTerms = checked, termsError = null) }
    }


    fun clearBanners() {
        _uiState.update { it.copy(errorBanner = null, infoBanner = null) }
    }

    fun onLoginScreenReady() {
        _uiState.update { state ->
            if (state.hasCompletedLoginBlink || state.shouldTriggerLoginBlink || state.isLoading) {
                state
            } else {
                state.copy(shouldTriggerLoginBlink = true)
            }
        }
    }

    fun onLoginBlinkFinished() {
        _uiState.update { state ->
            if (state.hasCompletedLoginBlink && !state.shouldTriggerLoginBlink) {
                state
            } else {
                state.copy(
                    hasCompletedLoginBlink = true,
                    shouldTriggerLoginBlink = false
                )
            }
        }
    }

    fun onRegisterScreenReady() {
        _uiState.update { state ->
            if (state.hasCompletedRegisterBlink || state.shouldTriggerRegisterBlink || state.isLoading) {
                state
            } else {
                state.copy(shouldTriggerRegisterBlink = true)
            }
        }
    }

    fun onRegisterBlinkFinished() {
        _uiState.update { state ->
            if (state.hasCompletedRegisterBlink && !state.shouldTriggerRegisterBlink) {
                state
            } else {
                state.copy(
                    hasCompletedRegisterBlink = true,
                    shouldTriggerRegisterBlink = false
                )
            }
        }
    }

    fun login(onSuccess: () -> Unit) {
        val state = _uiState.value
        val emailErr = validateEmail(state.email)
        val passErr = validatePassword(state.password)

        if (emailErr != null || passErr != null) {
            _uiState.update { it.copy(emailError = emailErr, passwordError = passErr) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            authRepository.login(state.email, state.password)
                .onSuccess { user ->
                    _uiState.update { it.copy(isLoading = false, authenticatedUser = user) }
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorBanner = err.message ?: "Đăng nhập thất bại. Vui lòng kiểm tra lại thông tin."
                        )
                    }
                }
        }
    }

    fun register(onSuccess: () -> Unit) {
        val state = _uiState.value
        val nameErr = if (state.fullName.trim().length < 2) "Vui lòng nhập họ và tên" else null
        val emailErr = validateEmail(state.email)
        val phoneErr = if (state.phone.trim().length < 9) "Vui lòng nhập số điện thoại Việt Nam hợp lệ" else null
        val passErr = validatePassword(state.password)
        val confirmErr = if (state.confirmPassword != state.password) "Mật khẩu xác nhận không khớp" else null
        val termsErr = if (!state.acceptedTerms) "Vui lòng chấp nhận Điều khoản & Điều kiện để tiếp tục" else null

        if (listOf(nameErr, emailErr, phoneErr, passErr, confirmErr, termsErr).any { it != null }) {
            _uiState.update {
                it.copy(
                    fullNameError = nameErr,
                    emailError = emailErr,
                    phoneError = phoneErr,
                    passwordError = passErr,
                    confirmPasswordError = confirmErr,
                    termsError = termsErr
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorBanner = null) }
            authRepository.register(
                fullName = state.fullName,
                email = state.email,
                phone = state.phone,
                password = state.password
            ).onSuccess { user ->
                _uiState.update { it.copy(isLoading = false, authenticatedUser = user) }
                onSuccess()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorBanner = err.message ?: "Đăng ký thất bại. Vui lòng thử lại."
                    )
                }
            }
        }
    }

    fun sendPasswordReset(email: String) {
        viewModelScope.launch {
            authRepository.requestPasswordReset(email)
                .onSuccess {
                    _uiState.update {
                        it.copy(infoBanner = "Hướng dẫn đặt lại mật khẩu đã được gửi đến $email")
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(errorBanner = err.message ?: "Không thể gửi email đặt lại mật khẩu.")
                    }
                }
        }
    }

    private fun validatePassword(password: String): String? {
        val codePointCount = password.codePointCount(0, password.length)
        val utf8ByteCount = password.toByteArray(Charsets.UTF_8).size
        return when {
            codePointCount < 8 -> "Mật khẩu phải có ít nhất 8 ký tự"
            utf8ByteCount > 72 -> "Mật khẩu vượt quá độ dài tối đa"
            else -> null
        }
    }

    private fun validateEmail(email: String): String? {
        val trimmed = email.trim()
        return when {
            trimmed.isEmpty() -> "Email không được để trống"
            !Patterns.EMAIL_ADDRESS.matcher(trimmed).matches() -> "Email không hợp lệ"
            else -> null
        }
    }
}
