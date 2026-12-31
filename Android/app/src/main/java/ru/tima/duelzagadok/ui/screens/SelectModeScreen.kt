package ru.tima.duelzagadok.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.tima.duelzagadok.core.Mode
import ru.tima.duelzagadok.ui.DuoGlassPanelStyle
import ru.tima.duelzagadok.ui.DuoGlassStyle
import ru.tima.duelzagadok.ui.DuoScreen
import ru.tima.duelzagadok.ui.DuoViewModel
import ru.tima.duelzagadok.ui.duoGlass
import ru.tima.duelzagadok.ui.theme.DuoColors

/**
 * Окно выбора режима: стрелка «назад», заголовок, пять плиток режимов
 * и кнопка «ВЫБРАТЬ РЕЖИМ». Выбранный режим возвращает пользователя на
 * главный экран, где над кнопкой «ИГРАТЬ» показывается его название.
 */
@Composable
fun SelectModeScreen(vm: DuoViewModel) {
    val chosen by vm.controller.chosenMode.collectAsState()
    var selected by remember { mutableStateOf(chosen ?: Mode.Riddle) }

    Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(46.dp)
                    .height(46.dp)
                    .duoGlass(RoundedCornerShape(12.dp), DuoGlassStyle)
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(12.dp))
                    .clickable { vm.screen.value = DuoScreen.Home },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Назад",
                    tint = Color.White
                )
            }
            Text(
                "ВЫБЕРИТЕ РЕЖИМ",
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = 20.sp,
                letterSpacing = 1.sp
            )
        }
        Spacer(Modifier.height(14.dp))

        val metas = modeMetas
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            for (i in metas.indices step 3) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    for (k in i until minOf(i + 3, metas.size)) {
                        ModeTile(
                            meta = metas[k],
                            selected = metas[k].mode == selected,
                            modifier = Modifier.weight(1f)
                        ) { selected = metas[k].mode }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF6C7BFF))
                .border(1.5.dp, Color(0x88C8D0FF), RoundedCornerShape(14.dp))
                .clickable {
                    vm.controller.chooseMode(selected)
                    vm.screen.value = DuoScreen.Home
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                "ВЫБРАТЬ РЕЖИМ",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )
        }
    }
}

@Composable
private fun ModeTile(meta: ModeMeta, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val grad = when (meta.mode) {
        Mode.Riddle -> listOf(Color(0xCC2B3A6B), Color(0xCC1A2240))
        Mode.Checkers -> listOf(Color(0xCC3A2B5B), Color(0xCC1E1730))
        Mode.Words -> listOf(Color(0xCC1F4B4B), Color(0xCC142B2B))
        Mode.TruthOrDare -> listOf(Color(0xCC5B2B3A), Color(0xCC2B1420))
        Mode.Watch -> listOf(Color(0xCC2B5B7A), Color(0xCC142A3A))
    }
    Box(
        modifier = modifier
            .height(150.dp)
            .duoGlass(RoundedCornerShape(16.dp), DuoGlassPanelStyle)
            .background(androidx.compose.ui.graphics.Brush.linearGradient(grad))
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) Color(0xFFB9C4FF) else Color(0x33FFFFFF),
                RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text(meta.icon, fontSize = 34.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                meta.title.uppercase(),
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = 15.sp
            )
            Text(meta.desc, color = Color(0xFFC8CFF5), fontSize = 11.sp)
        }
    }
}
