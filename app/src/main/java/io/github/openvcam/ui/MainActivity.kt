package io.github.openvcam.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.openvcam.store.FramingRepository
import io.github.openvcam.ui.screen.FramingScreen
import io.github.openvcam.ui.theme.OpenVCamTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FramingRepository.ensureInitialized(this)
        enableEdgeToEdge()
        setContent {
            OpenVCamTheme {
                FramingScreen()
            }
        }
    }
}
