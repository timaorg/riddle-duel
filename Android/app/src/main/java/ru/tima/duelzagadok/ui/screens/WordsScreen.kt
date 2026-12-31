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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.tima.duelzagadok.game.WordsLogic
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
import ru.tima.duelzagadok.ui.Pill
import ru.tima.duelzagadok.ui.ScoreBoard
import ru.tima.duelzagadok.ui.theme.DuoColors

@Composable
fun WordsScreen(vm: DuoViewModel) {
    val room by vm.controller.words.collectAsState()
    val me = vm.controller.myNick.value
    val myRole = vm.controller.myRole.value
    var input by remember { mutableStateOf("") }
    var flash by remember { mutableStateOf(false) }

    val ctx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(room?.lastAlert?.seq) {
        val alert = room?.lastAlert ?: return@LaunchedEffect
        if (alert.seq > 0) {
            flash = true
            runCatching {
                val vib = ctx.getSystemService(android.content.Context.VIBRATOR_SERVICE) as android.os.Vibrator
                if (android.os.Build.VERSION.SDK_INT >= 26) {
                    vib.vibrate(android.os.VibrationEffect.createWaveform(longArrayOf(0, 120, 60, 140), -1))
                } else {
                    @Suppress("DEPRECATION")
                    vib.vibrate(longArrayOf(0, 120, 60, 140), -1)
                }
            }
        }
    }
    if (flash) {
        LaunchedEffect(flash) {
            kotlinx.coroutines.delay(700)
            flash = false
        }
    }

    val r = room
    if (r == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Загрузка комнаты слов...", color = DuoColors.Muted) }
        return
    }
    val myTurn = r.turn == myRole
    val reqLetter = WordsLogic.getRequiredLetter(r.usedWords)

    Box(modifier = Modifier.fillMaxSize().background(if (flash) Color(0x22FF3B30) else Color.Transparent)) {
      ModeScreen(
          widthFraction = 0.5f, maxWidth = 760.dp, horizontalPadding = 12.dp, verticalPadding = 6.dp,
          header = {
              Column(modifier = androidx.compose.ui.Modifier.fillMaxWidth()) {
                  ModeTopBar("Слова") { vm.controller.leaveToMenu(); vm.screen.value = DuoScreen.Home }
                  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                      PillsRow(modifier = Modifier.weight(1f)) {
                          Pill("Комната: ${r.key}")
                          Pill("Всё: города, машины, имена, названия, страны")
                      }
                      GhostButton("Рестарт") { vm.controller.resetWords() }
                  }
              }
          }
      ) { _, _ ->
        ScoreBoard(
            (r.players.getOrNull(0) ?: "Игрок 1") + " (1)",
            r.scores.getOrElse(0) { 0 },
            r.players.getOrNull(1)?.ifEmpty { null } ?: "Ожидаем второго...",
            r.scores.getOrElse(1) { 0 },
            active0 = r.turn == 0, active1 = r.turn == 1
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("Ход: ${r.players.getOrNull(r.turn) ?: "Игрок ${r.turn + 1}"}")
            Pill(if (reqLetter.isEmpty()) "Буква: любая" else "Буква: ${reqLetter.uppercase()}")
            Pill("Слов: ${r.usedWords.size}")
        }
        Spacer(Modifier.height(6.dp))
        GlassCard(modifier = Modifier.fillMaxWidth().weight(1f)) {
            Column(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                    r.messages.forEach { m ->
                        ChatBubble(m.nick ?: "", m.text ?: "", mine = m.nick == me, kind = m.kind)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DuoTextField(
                        input, { input = it },
                        if (myTurn) "Введите слово (город, машина, имя, название, страна)..." else "Сейчас ход соперника",
                        Modifier.weight(1f), enabled = myTurn, onImeAction = {
                            if (input.isNotBlank() && myTurn) { vm.controller.sendWord(input); input = "" }
                        }
                    )
                    AccentButton("Отправить", enabled = myTurn) {
                        if (input.isNotBlank()) { vm.controller.sendWord(input); input = "" }
                    }
                }
                if (r.usedWords.isNotEmpty()) {
                    Text(
                        r.usedWords.joinToString(" · "),
                        color = DuoColors.Muted, fontSize = 11.sp,
                        maxLines = 2,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
      }
    }
}
