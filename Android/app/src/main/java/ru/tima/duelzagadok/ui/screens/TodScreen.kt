package ru.tima.duelzagadok.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.tima.duelzagadok.game.TodLogic
import ru.tima.duelzagadok.ui.AccentButton
import ru.tima.duelzagadok.ui.ChatBubble
import ru.tima.duelzagadok.ui.DuoScreen
import ru.tima.duelzagadok.ui.PillsRow
import ru.tima.duelzagadok.ui.ModeScreen
import ru.tima.duelzagadok.ui.ModeTopBar
import ru.tima.duelzagadok.ui.DuoTextField
import ru.tima.duelzagadok.ui.DuoViewModel
import ru.tima.duelzagadok.ui.GhostButton
import ru.tima.duelzagadok.ui.GlassCard
import ru.tima.duelzagadok.ui.DuoGlassPanelStyle
import ru.tima.duelzagadok.ui.duoGlass
import ru.tima.duelzagadok.ui.OkButton
import ru.tima.duelzagadok.ui.Pill
import ru.tima.duelzagadok.ui.theme.DuoColors

@Composable
fun TodScreen(vm: DuoViewModel) {
    val room by vm.controller.tod.collectAsState()
    val me = vm.controller.myNick.value
    val myRole = vm.controller.myRole.value
    var custom by remember { mutableStateOf("") }
    var chat by remember { mutableStateOf("") }
    var rp by remember { mutableStateOf(false) }

    val r = room
    if (r == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Загрузка «Правда или действие»...", color = DuoColors.Muted) }
        return
    }
    val angle by animateFloatAsState(targetValue = r.bottleAngle.toFloat(), animationSpec = tween(6000), label = "bottle")
    val p0 = r.players.getOrNull(0)?.ifEmpty { "Игрок 1" } ?: "Игрок 1"
    val p1 = r.players.getOrNull(1)?.ifEmpty { "Игрок 2" } ?: "Игрок 2"

    ModeScreen(
        widthFraction = 0.82f, maxWidth = 1120.dp, horizontalPadding = 12.dp, verticalPadding = 6.dp,
        header = {
            Column(modifier = Modifier.fillMaxWidth()) {
                ModeTopBar("Правда или действие") { vm.controller.leaveToMenu(); vm.screen.value = DuoScreen.Home }
                PillsRow {
                    Pill("Комната: ${r.key}")
                    Pill("Вы: ${if (myRole == 0) p0 else p1}")
                    Pill(
                        when (r.phase) {
                            "spinning" -> "Крутится..."
                            "choosing" -> "Выбор"
                            "proposing" -> "Предложение"
                            "active" -> if (r.choice == "truth") "Правда" else "Действие"
                            else -> "Ожидание"
                        }
                    )
                }
            }
        }
    ) { colW, screenH ->
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          // ===== левая колонка: бутылка (строго квадрат по высоте) и действия =====
          Column(
              modifier = Modifier.weight(0.56f).fillMaxHeight(),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            val bottleSide = minOf(colW * 0.56f, screenH * 0.5f)
            Box(
                modifier = Modifier.size(bottleSide),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier.fillMaxSize()
                        .duoGlass(CircleShape, DuoGlassPanelStyle)
                        .border(1.dp, DuoColors.Border, CircleShape)
                ) {
                    Text(
                        p0 + if (r.targetRole == 0) " 🎯" else "",
                        color = DuoColors.Text, fontSize = 11.sp,
                        fontWeight = if (r.targetRole == 0) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp)
                    )
                    Text(
                        p1 + if (r.targetRole == 1) " 🎯" else "",
                        color = DuoColors.Text, fontSize = 11.sp,
                        fontWeight = if (r.targetRole == 1) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp)
                    )
                    // бутылка
                    Box(
                        modifier = Modifier.align(Alignment.Center)
                            .size(width = bottleSide * 0.09f, height = bottleSide * 0.62f)
                            .rotate(angle)
                            .clip(RoundedCornerShape(8.dp))
                            .background(DuoColors.Accent.copy(alpha = 0.85f))
                    )
                }
            }
            val banner = when (r.phase) {
                "spinning" -> "Бутылка крутится..."
                "choosing" -> {
                    val tn = if (r.targetRole == 0) p0 else if (r.targetRole == 1) p1 else "никого"
                    "Бутылка указала на $tn" + if (myRole != r.targetRole) " — ждём выбор" else ""
                }
                "proposing" -> {
                    val tn = if (r.targetRole == 0) p0 else p1
                    val asker = if (r.targetRole == 0) 1 else 0
                    "$tn выбрал(а): ${if (r.choice == "truth") "Правда" else "Действие"}" +
                        if (myRole != asker) " — соперник выбирает/пишет вариант" else ""
                }
                "active" -> "Задание для ${if (r.targetRole == 0) p0 else p1}:"
                else -> "Нажмите «Начать», чтобы крутануть бутылку"
            }
            Text(banner, color = DuoColors.Text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)

            when (r.phase) {
                "choosing" -> {
                    if (myRole == r.targetRole) {
                        Text("Бутылка указала на вас — выберите «Правда» или «Действие»:", color = DuoColors.Muted, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OkButton("Правда", Modifier.weight(1f)) { vm.controller.todPick("truth") }
                            AccentButton("Действие", Modifier.weight(1f)) { vm.controller.todPick("dare") }
                        }
                    }
                }
                "proposing" -> {
                    val asker = if (r.targetRole == 0) 1 else 0
                    if (myRole == asker) {
                        val presets = TodLogic.presets(r.choice ?: "truth").take(3)
                        Text(
                            "Предложите ${if (r.choice == "truth") "вопрос (Правда)" else "задание (Действие)"} для " +
                                (if (r.targetRole == 0) p0 else p1),
                            color = DuoColors.Muted, fontSize = 11.sp
                        )
                        presets.forEach { p ->
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 1.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(DuoColors.Card)
                                    .clickable { vm.controller.todProposal(p) }
                                    .padding(6.dp)
                            ) {
                                Text(
                                    p, color = DuoColors.Text, fontSize = 11.sp,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DuoTextField(custom, { custom = it }, "Или напишите свой вариант...", Modifier.weight(1f), onImeAction = {
                                if (custom.isNotBlank()) { vm.controller.todProposal(custom); custom = "" }
                            })
                            AccentButton("Отправить") {
                                if (custom.isNotBlank()) { vm.controller.todProposal(custom); custom = "" }
                            }
                        }
                    }
                }
                "active" -> {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(r.taskText, color = DuoColors.Text, fontSize = 13.sp)
                    }
                    OkButton("Выполнено / Следующий круг", Modifier.fillMaxWidth()) { vm.controller.todComplete() }
                }
                else -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AccentButton("Начать (крутить бутылку)", Modifier.weight(1f)) { vm.controller.todSpin() }
                        GhostButton("Сброс") { vm.controller.todReset() }
                    }
                }
            }
          }

          // ===== правая колонка: чат (скроллится только список) =====
          GlassCard(modifier = Modifier.weight(0.44f).fillMaxHeight()) {
            Column(modifier = Modifier.fillMaxSize()) {
                Text("Чат и РП-действия", color = DuoColors.Text, fontWeight = FontWeight.SemiBold)
                Text("Подсказка: /me обнял или *улыбнулся*", color = DuoColors.Muted, fontSize = 11.sp)
                Spacer(Modifier.height(4.dp))
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                ) {
                    r.messages.forEach { m ->
                        ChatBubble(m.nick ?: "", m.text ?: "", mine = m.nick == me, kind = m.kind)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DuoTextField(chat, { chat = it }, "Написать сообщение или /me рп-действие...", Modifier.weight(1f), onImeAction = {
                        if (chat.isNotBlank()) { vm.controller.sendTodChat(chat, rp); chat = "" }
                    })
                    GhostButton("*РП*") { rp = !rp }
                    AccentButton("➤") {
                        if (chat.isNotBlank()) { vm.controller.sendTodChat(chat, rp); chat = "" }
                    }
                }
            }
          }
        }
    }
}
