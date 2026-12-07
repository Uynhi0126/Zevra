package com.zevra.android.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zevra.android.data.auth.SessionPreferences
import com.zevra.android.domain.model.UserSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

val Context.zevraDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "zevra_preferences"
)

@Singleton
class UserPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) : SessionPreferences {
    private object Keys {
        val PREFERRED_CITY_ID = intPreferencesKey("preferred_city_id")
        val LOGGED_IN_USER_ID = stringPreferencesKey("logged_in_user_id")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val BOOKING_REMINDERS_ENABLED = booleanPreferencesKey("booking_reminders_enabled")
        val LANGUAGE = stringPreferencesKey("language")
        val DARK_THEME_ENABLED = booleanPreferencesKey("dark_theme_enabled")
        val SHARE_ANALYTICS_ENABLED = booleanPreferencesKey("share_analytics_enabled")
    }

    companion object {
        const val DEFAULT_CITY_ID = 0 // Tất cả khu vực
    }

    override val preferredCityId: Flow<Int> = context.zevraDataStore.data.map { prefs ->
        prefs[Keys.PREFERRED_CITY_ID] ?: DEFAULT_CITY_ID
    }

    val loggedInUserId: Flow<String?> = context.zevraDataStore.data.map { prefs ->
        prefs[Keys.LOGGED_IN_USER_ID]
    }

    val settings: Flow<UserSettings> = context.zevraDataStore.data.map { prefs ->
        UserSettings(
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            bookingRemindersEnabled = prefs[Keys.BOOKING_REMINDERS_ENABLED] ?: true,
            language = prefs[Keys.LANGUAGE] ?: "Tiếng Việt",
            darkThemeEnabled = prefs[Keys.DARK_THEME_ENABLED] ?: false,
            shareAnalyticsEnabled = prefs[Keys.SHARE_ANALYTICS_ENABLED] ?: true
        )
    }

    suspend fun setPreferredCityId(cityId: Int) {
        context.zevraDataStore.edit { prefs ->
            prefs[Keys.PREFERRED_CITY_ID] = cityId
        }
    }

    override suspend fun setLoggedInUserId(userId: String?) {
        context.zevraDataStore.edit { prefs ->
            if (userId == null) {
                prefs.remove(Keys.LOGGED_IN_USER_ID)
            } else {
                prefs[Keys.LOGGED_IN_USER_ID] = userId
            }
        }
    }

    suspend fun saveSettings(settings: UserSettings) {
        context.zevraDataStore.edit { prefs ->
            prefs[Keys.NOTIFICATIONS_ENABLED] = settings.notificationsEnabled
            prefs[Keys.BOOKING_REMINDERS_ENABLED] = settings.bookingRemindersEnabled
            prefs[Keys.LANGUAGE] = settings.language
            prefs[Keys.DARK_THEME_ENABLED] = settings.darkThemeEnabled
            prefs[Keys.SHARE_ANALYTICS_ENABLED] = settings.shareAnalyticsEnabled
        }
    }
}
