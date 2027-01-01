package ru.tima.duelzagadok

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import ru.tima.duelzagadok.ui.DuoVersusRoot
import ru.tima.duelzagadok.ui.theme.DuoVersusTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Жёстко горизонтальная ориентация: вертикальный режим заблокирован.
        requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        // Единый edge-to-edge на всех версиях Android: контент рисуется под
        // системными панелями, а отступы под вырез/панели добавляет Compose.
        enableEdgeToEdge()
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContent {
            DuoVersusTheme {
                DuoVersusRoot()
            }
        }
    }
}
