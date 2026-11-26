package io.github.openvcam.ui

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.openvcam.store.FramingRepository
import io.github.openvcam.ui.screen.FramingScreen
import io.github.openvcam.ui.screen.OnboardingScreen
import io.github.openvcam.ui.theme.OpenVCamTheme

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FramingRepository.ensureInitialized(this)
        enableEdgeToEdge()
        setContent {
            OpenVCamTheme {
                val onboardingCompleted by FramingRepository.onboardingCompleted.collectAsState()
                if (!onboardingCompleted) {
                    OnboardingScreen(
                        onFinish = { FramingRepository.setOnboardingCompleted(true) }
                    )
                } else {
                    FramingScreen(
                        currentLanguage = AppLocaleManager.getCurrentLanguage(this),
                        onSelectLanguage = { lang ->
                            AppLocaleManager.applyLanguage(this, lang)
                        },
                        onReplayOnboarding = {
                            FramingRepository.setOnboardingCompleted(false)
                        }
                    )
                }
            }
        }
    }
}
