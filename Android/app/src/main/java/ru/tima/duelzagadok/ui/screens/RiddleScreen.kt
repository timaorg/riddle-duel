package ru.tima.duelzagadok.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ru.tima.duelzagadok.game.GameData
import ru.tima.duelzagadok.ui.AccentButton
import ru.tima.duelzagadok.ui.BadButton
import ru.tima.duelzagadok.ui.ChatBubble
import ru.tima.duelzagadok.ui.DuoScreen
import ru.tima.duelzagadok.ui.ModeScreen
import ru.tima.duelzagadok.ui.ModeTopBar
import ru.tima.duelzagadok.ui.DuoTextField
import ru.tima.duelzagadok.ui.DuoViewModel
import ru.tima.duelzagadok.ui.GhostButton
import ru.tima.duelzagadok.ui.GlassCard
import ru.tima.duelzagadok.ui.OkButton
import ru.tima.duelzagadok.ui.Pill
import ru.tima.duelzagadok.ui.SelectableChip
import ru.tima.duelzagadok.ui.ScoreBoard
import ru.tima.duelzagadok.ui.SectionTitle
import ru.tima.duelzagadok.ui.theme.DuoColors

@Composable
fun RiddleScreen(vm: DuoViewModel) {
    val room by vm.controller.riddle.collectAsState()
    val overlay by vm.controller.overlay.collectAsState()
    val me = vm.controller.myNick.value
    val myRole = vm.controller.myRole.value
    var tab by remember { mutableStateOf(0) }
    var talk by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("") }
    var hint by remember { mutableStateOf("") }
    var remaining by remember { mutableStateOf(0) }

    LaunchedEffect(room) {
        hint = ""
    }
    LaunchedEffect(overlay?.seq) {
        val ov = overlay ?: return@LaunchedEffect
        delay(2200)
        if (vm.controller.overlay.value?.seq == ov.seq) vm.controller.dismissOverlay()
    }
    LaunchedEffect(room?.endTime, room?.paused, room?.lockedUntil, room?.finished) {
        while (true) {
            val r = room ?: break
            val now = System.currentTimeMillis()
            remaining = when {
                r.paused -> -1
                r.lockedUntil != 0L && now < r.lockedUntil -> -2
                else -> maxOf(0, ((r.endTime - now) / 1000.0).toInt())
            }
            delay(250)
        }
    }

    val r = room
    if (r == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Загрузка комнаты...", color = DuoColors.Muted) }
        return
    }
    val myTurn = r.turn == myRole
    val ansLocked = r.lockedUntil != 0L && System.currentTimeMillis() < r.lockedUntil
    val host = vm.controller.isHost()

    Box(modifier = Modifier.fillMaxSize()) {
      ModeScreen(
          widthFraction = 0.82f, maxWidth = 1120.dp, horizontalPadding = 12.dp, verticalPadding = 6.dp,
          header = {
              Column(modifier = Modifier.fillMaxWidth()) {
                  ModeTopBar("Загадки", onExit = { vm.controller.leaveToMenu() })
              }
          }
      ) { _, _ ->
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          // ===== левая колонка: счёт и загадка =====
          Column(
              modifier = Modifier.weight(0.58f).fillMaxHeight(),
              verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            ScoreBoard(
                (r.players.getOrNull(0) ?: "Владелец") + " 👑",
                r.scores.getOrElse(0) { 0 },
                r.players.getOrNull(1)?.ifEmpty { null } ?: "Ожидаем второго...",
                r.scores.getOrElse(1) { 0 },
                active0 = r.turn == 0 && !r.finished,
                active1 = r.turn == 1 && !r.finished
            )
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // Уровень и время раунда — их можно менять прямо в режиме.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        Text("Уровень:", color = DuoColors.Muted, fontSize = 10.sp)
                        listOf("easy" to "Лёгкий", "hard" to "Сложный", "extreme" to "Экстремальный", "logic" to "На логику").forEach { (id, label) ->
                            SelectableChip(label, selected = r.level == id) {
                                vm.controller.riddleSetSettings(level = id)
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState())
                    ) {
                        Text("Время:", color = DuoColors.Muted, fontSize = 10.sp)
                        listOf(15, 20, 30, 45, 60).forEach { sec ->
                            SelectableChip(sec.toString(), selected = r.duration == sec) {
                                vm.controller.riddleSetSettings(duration = sec)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Pill("Ход: ${r.players.getOrNull(r.turn) ?: "Игрок ${r.turn + 1}"}")
                        Pill("Попыток: ${r.attemptsLeft} / ${GameData.MAX_ATTEMPTS}")
                        Pill("Раунд ${minOf(r.round, r.maxRounds)} / ${r.maxRounds}")
                    }
                    Text(
                        when {
                            r.paused -> "⏸"
                            r.lockedUntil != 0L && System.currentTimeMillis() < r.lockedUntil -> "✓"
                            else -> remaining.toString()
                        },
                        fontSize = 22.sp, fontWeight = FontWeight.Black, color = DuoColors.Accent,
                        modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
                    )
                    Text(r.current.q, color = DuoColors.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Ответ — в чате «2. Ответ на загадку», проверка авто.",
                        color = DuoColors.Muted, fontSize = 10.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GhostButton("Подсказка", Modifier.weight(1f)) { hint = "Подсказка: ${r.current.h}" }
                        if (host) GhostButton("Новая загадка", Modifier.weight(1f)) { vm.controller.riddleHostNew() }
                    }
                    if (hint.isNotEmpty()) Text(hint, color = DuoColors.Gold, fontSize = 12.sp)
                    if (host) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OkButton("Засчитано (+1)", Modifier.weight(1f)) { vm.controller.riddleHostOk() }
                            BadButton("Мимо / Время", Modifier.weight(1f)) { vm.controller.riddleHostFail() }
                        }
                    }
                    if (r.finished) {
                        val s0 = r.scores.getOrElse(0) { 0 }
                        val s1 = r.scores.getOrElse(1) { 0 }
                        val title = if (s0 == s1) "Ничья ($s0:$s1)" else "Победил " +
                            (if (s0 > s1) (r.players.getOrNull(0) ?: "Игрок 1") else (r.players.getOrNull(1) ?: "Игрок 2"))
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column {
                                Text(title, color = DuoColors.Text, fontWeight = FontWeight.Bold)
                                Text(r.wish, color = DuoColors.Muted, fontSize = 12.sp)
                                Spacer(Modifier.height(4.dp))
                                AccentButton("Реванш", Modifier.fillMaxWidth()) { vm.controller.riddleRematch() }
                            }
                        }
                    }
                }
            }
          }

          // ===== правая колонка: чат, прокручивается только список сообщений =====
          GlassCard(modifier = Modifier.weight(0.42f).fillMaxHeight()) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GhostButton("1. Общение", Modifier.weight(1f)) { tab = 0 }
                    GhostButton("2. Ответ на загадку", Modifier.weight(1f)) { tab = 1 }
                }
                Spacer(Modifier.height(4.dp))
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                ) {
                    if (tab == 0) {
                        r.talk.forEach { m -> ChatBubble(m.nick, m.text, mine = m.nick == me) }
                    } else {
                        r.answers.forEach { m ->
                            ChatBubble(
                                m.nick ?: "ИИ",
                                (m.text ?: "") + if (m.match == true) " ✓ засчитано" else if (m.wrong == true) " ✗ мимо" else "",
                                mine = m.nick == me
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                if (tab == 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DuoTextField(talk, { talk = it }, "Написать в общий чат...", Modifier.weight(1f), onImeAction = {
                            if (talk.isNotBlank()) { vm.controller.sendTalk(talk); talk = "" }
                        })
                        AccentButton("Отправить") {
                            if (talk.isNotBlank()) { vm.controller.sendTalk(talk); talk = "" }
                        }
                    }
                } else {
                    val enabled = myTurn && !ansLocked && !r.paused && !r.finished
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DuoTextField(
                            answer, { answer = it },
                            if (r.finished) "Игра завершена" else if (myTurn) "Ваш вариант ответа..." else "Сейчас ход соперника",
                            Modifier.weight(1f), enabled = enabled, onImeAction = {
                                if (answer.isNotBlank() && enabled) { vm.controller.sendRiddleAnswer(answer); answer = "" }
                            }
                        )
                        OkButton("Ответить", Modifier.weight(0.4f)) {
                            if (answer.isNotBlank() && enabled) { vm.controller.sendRiddleAnswer(answer); answer = "" }
                        }
                    }
                }
            }
          }
        }
      }

    overlay?.let { ov ->
        Box(
            modifier = Modifier.fillMaxSize().background(Color(0xCC000000)),
            contentAlignment = Alignment.Center
        ) {
            GlassCard(modifier = Modifier.padding(24.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(if (ov.correct) "✅ Верно!" else "❌", fontSize = 34.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    Text("Ответ: ${ov.answer}", color = DuoColors.Text, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    if (ov.custom.isNotEmpty()) {
                        Spacer(Modifier.height(4.dp))
                        Text(ov.custom, color = DuoColors.Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
                    }
                    Spacer(Modifier.height(10.dp))
                    GhostButton("Скрыть") { vm.controller.dismissOverlay() }
                }
            }
        }
    }
    }
}
