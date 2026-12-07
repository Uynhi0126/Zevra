package com.zevra.android.data.repository

import com.zevra.android.data.local.datastore.UserPreferencesDataStore
import com.zevra.android.domain.model.AppNotification
import com.zevra.android.domain.model.FaqItem
import com.zevra.android.domain.model.UserSettings
import com.zevra.android.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LocalSettingsRepository @Inject constructor(
    private val preferencesDataStore: UserPreferencesDataStore
) : SettingsRepository {

    private val notificationsFlow = MutableStateFlow<List<AppNotification>>(emptyList())

    override val settings: Flow<UserSettings> = preferencesDataStore.settings

    override val notifications: Flow<List<AppNotification>> = notificationsFlow.asStateFlow()

    override suspend fun updateSettings(transform: (UserSettings) -> UserSettings) {
        val current = preferencesDataStore.settings.first()
        preferencesDataStore.saveSettings(transform(current))
    }

    override suspend fun markAllNotificationsRead() {
        notificationsFlow.value = notificationsFlow.value.map { it.copy(isUnread = false) }
    }

    override fun getFaqItems(): List<FaqItem> = listOf(
        FaqItem(
            id = "faq_1",
            category = "Đặt lịch",
            question = "Tôi có thể đặt lịch trước tối đa bao nhiêu ngày?",
            answer = "Bạn có thể đặt lịch Làm đẹp hoặc đặt bàn Ẩm thực trước tối đa 30 ngày kể từ hiện tại."
        ),
        FaqItem(
            id = "faq_2",
            category = "Hủy lịch",
            question = "Chính sách hủy lịch hẹn của ZEVRA là gì?",
            answer = "Khách hàng có thể tự hủy lịch hẹn ở trạng thái Đã xác nhận trước giờ hẹn ít nhất 2 tiếng."
        ),
        FaqItem(
            id = "faq_3",
            category = "Đánh giá",
            question = "Khi nào tôi có thể gửi đánh giá cho cơ sở?",
            answer = "Bạn có thể gửi một đánh giá duy nhất sau khi lịch hẹn đã được cơ sở xác nhận Hoàn thành."
        )
    )
}
