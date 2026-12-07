package com.zevra.android

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zevra.android.data.auth.AuthSessionEvents
import com.zevra.android.domain.model.UserSettings
import com.zevra.android.domain.repository.SettingsRepository
import com.zevra.android.presentation.navigation.ZevraNavGraph
import com.zevra.android.presentation.theme.ZevraTheme
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var authSessionEvents: AuthSessionEvents

    override fun attachBaseContext(newBase: Context) {
        val viLocale = Locale("vi", "VN")
        Locale.setDefault(viLocale)
        val config = Configuration(newBase.resources.configuration).apply {
            setLocale(viLocale)
        }
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = UserSettings()
            )
            ZevraTheme(darkTheme = settings.darkThemeEnabled) {
                ZevraNavGraph(authSessionEvents = authSessionEvents)
            }
        }
    }
}
