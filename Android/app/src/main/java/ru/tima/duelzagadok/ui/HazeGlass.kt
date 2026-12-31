package ru.tima.duelzagadok.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Единое состояние Haze для всего приложения: фон-источник помечается
 * Modifier.hazeSource, а панели — Modifier.duoGlass (настоящее размытие фона
 * за панелью, glassmorphism).
 */
val LocalDuoHazeState = compositionLocalOf<HazeState?> { null }

@Composable
fun rememberDuoHazeState(): HazeState = remember { HazeState() }

/** Стеклянный стиль: тёмная подложка + лёгкий белый тон + шум, блюр 26dp. */
val DuoGlassStyle = HazeStyle(
    backgroundColor = Color(0xFF14122A),
    tints = listOf(HazeTint(Color(0x1FFFFFFF))),
    blurRadius = 26.dp,
    noiseFactor = 0.08f,
    fallbackTint = HazeTint(Color(0xFF14122A))
)

val DuoGlassPanelStyle = HazeStyle(
    backgroundColor = Color(0xFF100D20),
    tints = listOf(HazeTint(Color(0x14FFFFFF))),
    blurRadius = 30.dp,
    noiseFactor = 0.06f,
    fallbackTint = HazeTint(Color(0xFF100D20))
)

val DuoGlassChipStyle = HazeStyle(
    backgroundColor = Color(0xFF1A1730),
    tints = listOf(HazeTint(Color(0x24FFFFFF))),
    blurRadius = 18.dp,
    noiseFactor = 0.05f,
    fallbackTint = HazeTint(Color(0xFF1A1730))
)

/** Применяет настоящее стекло (Haze backdrop-blur) к панели с формой [shape]. */
@Composable
fun Modifier.duoGlass(
    shape: Shape,
    style: HazeStyle = DuoGlassStyle
): Modifier {
    val state = LocalDuoHazeState.current
    val base = this.clip(shape)
    // Fallback (нет Haze-состояния): обычная тёмная подложка, чтобы панель не была прозрачной.
    return if (state != null) base.hazeEffect(state = state, style = style)
    else base.background(style.backgroundColor)
}
