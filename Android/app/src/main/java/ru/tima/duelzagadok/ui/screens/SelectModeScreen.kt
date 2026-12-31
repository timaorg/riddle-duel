package ru.tima.duelzagadok.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.graphics.Brush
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

/**
 * Окно выбора режима: стрелка «назад», заголовок, пять плиток режимов
 * (2 сверху + 3 снизу, вписываются в экран без прокрутки) и кнопка
 * «ВЫБРАТЬ РЕЖИМ» справа внизу.
 */
@Composable
fun SelectModeScreen(vm: DuoViewModel) {
    val chosen by vm.controller.chosenMode.collectAsState()
    var selected by remember { mutableStateOf(chosen ?: Mode.Riddle) }
    val metas = modeMetas.take(5)
    fun close() { if (!vm.back()) vm.rootTo(vm.modeSelectReturn.value) }

    Box(modifier = Modifier.fillMaxSize().padding(14.dp)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(44.dp)
                        .duoGlass(RoundedCornerShape(12.dp), DuoGlassStyle)
                        .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(12.dp))
                        .clickable { close() },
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
            Spacer(Modifier.height(10.dp))

            // Верхний ряд — 2 широкие плитки
            Row(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (k in 0 until 2) {
                    ModeTile(
                        meta = metas[k],
                        selected = metas[k].mode == selected,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    ) { selected = metas[k].mode }
                }
            }
            Spacer(Modifier.height(10.dp))

            // Нижний ряд — 3 плитки
            Row(
                modifier = Modifier.weight(0.85f).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (k in 2 until metas.size) {
                    ModeTile(
                        meta = metas[k],
                        selected = metas[k].mode == selected,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    ) { selected = metas[k].mode }
                }
            }
            Spacer(Modifier.height(10.dp))

            // Кнопка «ВЫБРАТЬ РЕЖИМ» — справа внизу, не на всю ширину
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Box(
                    modifier = Modifier
                        .width(230.dp)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF8FA0FF))
                        .border(1.5.dp, Color(0x88C8D0FF), RoundedCornerShape(12.dp))
                        .clickable {
                            if (vm.modeSelectReturn.value == DuoScreen.Menu) {
                                vm.controller.setRoomMode(selected)
                            } else {
                                vm.controller.chooseMode(selected)
                            }
                            close()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "ВЫБРАТЬ РЕЖИМ",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeTile(meta: ModeMeta, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val grad = when (meta.mode) {
        Mode.Riddle -> listOf(Color(0xCC2E3F72), Color(0xCC1C2544))
        Mode.Checkers -> listOf(Color(0xCC3A2B5B), Color(0xCC1E1730))
        Mode.Words -> listOf(Color(0xCC1F4B4B), Color(0xCC142B2B))
        Mode.TruthOrDare -> listOf(Color(0xCC5B2B3A), Color(0xCC2B1420))
        Mode.Watch -> listOf(Color(0xCC2B5B7A), Color(0xCC142A3A))
    }
    Box(
        modifier = modifier
            .duoGlass(RoundedCornerShape(14.dp), DuoGlassPanelStyle)
            .background(Brush.verticalGradient(grad))
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) Color(0xFFC2CCFF) else Color(0x33FFFFFF),
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text(meta.icon, fontSize = 26.sp)
            Spacer(Modifier.height(2.dp))
            Text(
                meta.title.uppercase(),
                color = Color.White,
                fontWeight = FontWeight.Black,
                fontSize = 13.sp
            )
            Text(meta.desc, color = Color(0xFFC8CFF5), fontSize = 10.sp)
        }
    }
}
