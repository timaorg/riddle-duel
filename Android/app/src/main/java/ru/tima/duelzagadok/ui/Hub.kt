package ru.tima.duelzagadok.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ru.tima.duelzagadok.ui.theme.DuoColors

/**
 * Стиль «хаба» как в примере: тёмный фиолетово-синий фон с размытыми
 * световыми пятнами (iOS-подобное размытие) и стеклянные панели.
 */
@Composable
fun HubBackground(modifier: Modifier = Modifier, active: Boolean = true) {
    Box(modifier = modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(Color(0xFF141022), Color(0xFF1A1233), Color(0xFF0E0B1C)))
    )) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .blur(60.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xCC4B2AA8), Color.Transparent),
                            center = Offset(600f, 200f),
                            radius = 900f
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xAA2B6CB0), Color.Transparent),
                            center = Offset(1800f, 800f),
                            radius = 1000f
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0x885B21B6), Color.Transparent),
                            center = Offset(900f, 1400f),
                            radius = 1100f
                        )
                    )
            )
        }
        // Затемняющая вуаль, как в интерфейсах iOS.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x33000000))
        )
    }
}

@Composable
fun ReadyGlassPanel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0x3312182E))
            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
            .padding(12.dp)
    ) { content() }
}
