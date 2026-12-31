package ru.tima.duelzagadok.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object DuoColors {
    val Bg = Color(0xFF070B14)
    val BgDeep = Color(0xFF050811)
    val Card = Color(0x17FFFFFF)
    val CardStrong = Color(0x26FFFFFF)
    val Text = Color(0xFFF7FAFF)
    val Muted = Color(0xB8E2ECFF)
    val Accent = Color(0xFFFF8A3D)
    val Ok = Color(0xFF34C759)
    val Bad = Color(0xFFFF3B30)
    val Border = Color(0x3DFFFFFF)
    val Blue = Color(0xFF4CC9F0)
    val Purple = Color(0xFFA855F7)
    val Pink = Color(0xFFFF5C8A)
    val Gold = Color(0xFFFFD166)
}

private val DuoScheme = darkColorScheme(
    primary = DuoColors.Accent,
    onPrimary = Color(0xFF1A1006),
    secondary = DuoColors.Blue,
    onSecondary = Color(0xFF04161F),
    background = DuoColors.Bg,
    onBackground = DuoColors.Text,
    surface = Color(0xFF121826),
    onSurface = DuoColors.Text,
    surfaceVariant = Color(0xFF1B2336),
    onSurfaceVariant = DuoColors.Muted,
    outline = DuoColors.Border,
    error = DuoColors.Bad
)

private val DuoTypography = Typography(
    bodyLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium, color = DuoColors.Text),
    bodyMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium, color = DuoColors.Text),
    bodySmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = DuoColors.Muted),
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = DuoColors.Text),
    titleMedium = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = DuoColors.Text),
    titleSmall = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = DuoColors.Text),
    labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = DuoColors.Text)
)

@Composable
fun DuoVersusTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DuoScheme,
        typography = DuoTypography,
        content = content
    )
}
