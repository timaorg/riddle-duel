package ru.tima.duelzagadok

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import ru.tima.duelzagadok.ui.DuoVersusRoot
import ru.tima.duelzagadok.ui.theme.DuoVersusTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Жёстко горизонтальная ориентация: вертикальный режим заблокирован.
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContent {
            DuoVersusTheme {
                DuoVersusRoot()
            }
        }
    }
}
