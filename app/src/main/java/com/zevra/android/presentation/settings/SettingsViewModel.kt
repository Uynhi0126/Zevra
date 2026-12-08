package com.zevra.android.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zevra.android.domain.model.FaqItem
import com.zevra.android.domain.model.Review
import com.zevra.android.domain.model.UserSettings
import com.zevra.android.domain.repository.AuthRepository
import com.zevra.android.domain.repository.ReviewRepository
import com.zevra.android.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsAndSupportUiState(
    val settings: UserSettings = UserSettings(),
    val userReviews: List<Review> = emptyList(),
    val faqItems: List<FaqItem> = emptyList(),
    val faqSearchQuery: String = "",
    val isProcessing: Boolean = false,
    val feedbackMessage: String? = null,
    val errorMessage: String? = null
) {
    val filteredFaqItems: List<FaqItem>
        get() {
            val q = faqSearchQuery.trim().lowercase()
            return if (q.isEmpty()) faqItems
            else faqItems.filter {
                it.question.lowercase().contains(q) ||
                    it.answer.lowercase().contains(q) ||
                    it.category.lowercase().contains(q)
            }
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val reviewRepository: ReviewRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SettingsAndSupportUiState(faqItems = settingsRepository.getFaqItems())
    )
    val uiState: StateFlow<SettingsAndSupportUiState> = _uiState.asStateFlow()

    init {
        observeData()
    }

    private fun observeData() {
        viewModelScope.launch {
            val userReviewsFlow = authRepository.currentUser.flatMapLatest { user ->
                if (user == null) flowOf(emptyList())
                else reviewRepository.observeReviewsByCurrentUser()
            }

            combine(
                settingsRepository.settings,
                userReviewsFlow
            ) { settings, reviews ->
                settings to reviews
            }.collect { (settings, reviews) ->
                _uiState.update {
                    it.copy(
                        settings = settings,
                        userReviews = reviews
                    )
                }
            }
        }
    }

    fun toggleNotifications(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateSettings { it.copy(notificationsEnabled = enabled) }
        }
    }

    fun toggleBookingReminders(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateSettings { it.copy(bookingRemindersEnabled = enabled) }
        }
    }

    fun setLanguage(language: String) {
        viewModelScope.launch {
            settingsRepository.updateSettings { it.copy(language = language) }
            _uiState.update { it.copy(feedbackMessage = "Đã cập nhật ngôn ngữ sang $language.") }
        }
    }

    fun toggleDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateSettings { it.copy(darkThemeEnabled = enabled) }
        }
    }

    fun toggleShareAnalytics(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updateSettings { it.copy(shareAnalyticsEnabled = enabled) }
        }
    }

    fun changePassword(currentPassword: String, newPassword: String, confirmPassword: String, onSuccess: () -> Unit) {
        if (newPassword != confirmPassword) {
            _uiState.update { it.copy(errorMessage = "Mật khẩu mới xác nhận không khớp.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true, errorMessage = null, feedbackMessage = null) }
            authRepository.changePassword(currentPassword, newPassword)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isProcessing = false,
                            feedbackMessage = "Mật khẩu của bạn đã được cập nhật thành công."
                        )
                    }
                    onSuccess()
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isProcessing = false,
                            errorMessage = err.message ?: "Không thể cập nhật mật khẩu. Vui lòng thử lại."
                        )
                    }
                }
        }
    }

    fun onFaqSearchChange(query: String) {
        _uiState.update { it.copy(faqSearchQuery = query) }
    }

    fun submitSupportIssue(topic: String, description: String) {
        if (description.trim().length < 10) {
            _uiState.update { it.copy(errorMessage = "Vui lòng mô tả sự cố của bạn ít nhất 10 ký tự.") }
            return
        }
        _uiState.update {
            it.copy(
                errorMessage = null,
                feedbackMessage = "Yêu cầu hỗ trợ \"$topic\" đã được tiếp nhận. Đội ngũ chăm sóc khách hàng Zevra sẽ phản hồi sớm."
            )
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(feedbackMessage = null, errorMessage = null) }
    }
}
