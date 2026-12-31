package ru.tima.duelzagadok.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ru.tima.duelzagadok.ui.theme.DuoColors

enum class DuoScreen {
    Home, Menu, Lobby, Game, Words, Checkers, TruthOrDare, Watch,
    Profile, Auth, Settings, Friends, Requests, Chat
}

@Composable
fun DuoVersusRoot() {
    var screen by remember { mutableStateOf(DuoScreen.Home) }

    Box(modifier = Modifier.fillMaxSize().background(DuoColors.Bg)) {
        LiquidBackground()
        AnimatedContent(
            targetState = screen,
            transitionSpec = { fadeIn(tween(280)) togetherWith fadeOut(tween(200)) },
            label = "screen"
        ) { target ->
            SystemBarsBox {
                when (target) {
                    DuoScreen.Home -> HomeScreen(onDone = { screen = DuoScreen.Menu })
                    DuoScreen.Menu -> MenuScreen(
                        onOpen = { screen = it },
                        onSelectMode = { mode -> }
                    )
                    else -> PlaceholderScreen(target.name)
                }
            }
        }
    }
}

@Composable
private fun SystemBarsBox(content: @Composable () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
        content()
    }
}

@Composable
private fun LiquidBackground() {
    val transition = rememberInfiniteTransition(label = "bg")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7000, easing = LinearEasing), RepeatMode.Reverse),
        label = "phase"
    )
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        // base gradient
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF050811), Color(0xFF0D1324), Color(0xFF070B14))
            )
        )
        // radial blobs
        drawCircle(
            color = Color(0x55FF8A3D),
            radius = w * 0.55f,
            center = Offset(w * (0.18f + 0.06f * phase), h * (0.20f - 0.04f * phase)),
            alpha = 0.55f
        )
        drawCircle(
            color = Color(0x5538BDF8),
            radius = w * 0.60f,
            center = Offset(w * (0.86f - 0.06f * phase), h * (0.24f + 0.05f * phase)),
            alpha = 0.5f
        )
        drawCircle(
            color = Color(0x55A855F7),
            radius = w * 0.66f,
            center = Offset(w * (0.52f + 0.05f * phase), h * (0.88f - 0.05f * phase)),
            alpha = 0.5f
        )
    }
}

@Composable
private fun HomeScreen(onDone: () -> Unit) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        visible = true
        delay(1400)
        onDone()
    }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "DuoVersus",
                fontSize = 46.sp,
                fontWeight = FontWeight.Black,
                color = DuoColors.Text,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Дуэль и режимы на двоих",
                fontSize = 16.sp,
                color = DuoColors.Muted
            )
            Spacer(Modifier.height(26.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("🧩", "♟️", "📝", "🍾", "🎬").forEach { emoji ->
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(DuoColors.Card)
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(emoji, fontSize = 20.sp) }
                }
            }
        }
    }
}

@Composable
private fun MenuScreen(onOpen: (DuoScreen) -> Unit, onSelectMode: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("DuoVersus", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = DuoColors.Text)
        Text("Главное меню — каркас навигации парящего приложения", fontSize = 13.sp, color = DuoColors.Muted)
        Spacer(Modifier.height(6.dp))
        listOf(
            "Профиль" to DuoScreen.Profile,
            "Вход и регистрация" to DuoScreen.Auth,
            "Друзья" to DuoScreen.Friends,
            "Запросы" to DuoScreen.Requests,
            "Чат друзей" to DuoScreen.Chat,
            "Настройка профиля" to DuoScreen.Settings
        ).forEach { (label, target) ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(DuoColors.Card)
                    .clickable { onOpen(target) }
                    .padding(14.dp)
            ) {
                Text(label, color = DuoColors.Text)
            }
        }
    }
}

@Composable
private fun PlaceholderScreen(name: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(name, color = DuoColors.Muted)
    }
}
