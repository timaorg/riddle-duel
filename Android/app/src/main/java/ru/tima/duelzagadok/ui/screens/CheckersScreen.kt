package ru.tima.duelzagadok.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.tima.duelzagadok.game.CheckersLogic
import ru.tima.duelzagadok.ui.AccentButton
import ru.tima.duelzagadok.ui.ChatBubble
import ru.tima.duelzagadok.ui.DuoScreen
import ru.tima.duelzagadok.ui.ModeScreen
import ru.tima.duelzagadok.ui.ModeTopBar
import ru.tima.duelzagadok.ui.DuoTextField
import ru.tima.duelzagadok.ui.DuoViewModel
import ru.tima.duelzagadok.ui.GhostButton
import ru.tima.duelzagadok.ui.GlassCard
import ru.tima.duelzagadok.ui.Pill
import ru.tima.duelzagadok.ui.theme.DuoColors

@Composable
fun CheckersScreen(vm: DuoViewModel) {
    val room by vm.controller.checkers.collectAsState()
    val selected by vm.controller.checkersSelected.collectAsState()
    val targets by vm.controller.checkersTargets.collectAsState()
    val me = vm.controller.myNick.value
    var chat by remember { mutableStateOf("") }

    val r = room
    if (r == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Загрузка шашек...", color = DuoColors.Muted) }
        return
    }
    val mySide = if (vm.controller.myRole.value == 1) "b" else "w"
    val flip = mySide == "b"
    val myTurn = r.turn == mySide

    ModeScreen(
        widthFraction = 0.95f, maxWidth = 1400.dp, horizontalPadding = 12.dp, verticalPadding = 6.dp,
        header = {
            Column(modifier = Modifier.fillMaxWidth()) {
                ModeTopBar(
                    title = "Шашки",
                    onExit = { vm.controller.leaveToMenu() },
                    status = {
                        Pill("Сторона: ${if (mySide == "w") "Белые" else "Чёрные"}")
                        Pill(if (r.finished) "Финал" else "Ход: ${if (r.turn == "w") "Белые" else "Чёрные"}")
                    }
                )
            }
        }
    ) { colW, screenH ->
        val gap = 10.dp
        val leftW = (colW - gap) * (1.5f / 2.25f)
        val availH = screenH - 14.dp
        val boardSide = minOf(leftW, availH)
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          // ===== левая колонка: доска строго квадратная и по высоте экрана =====
          Column(
              modifier = Modifier.weight(1.5f).fillMaxHeight(),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Top
          ) {
            Box(modifier = Modifier.size(boardSide)) {
              Column(
                  modifier = Modifier
                      .fillMaxSize()
                      .clip(RoundedCornerShape(12.dp))
                      .background(Color(0xFF101827))
              ) {
                for (vr in 0 until 8) {
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        for (vc in 0 until 8) {
                            val row = if (flip) 7 - vr else vr
                            val col = if (flip) 7 - vc else vc
                            val dark = (row + col) % 2 == 1
                            val isSel = selected?.let { it[0] == row && it[1] == col } == true
                            val isTarget = targets.any { it[0] == row && it[1] == col }
                            val piece = r.board.getOrNull(row)?.getOrNull(col)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .background(
                                        when {
                                            isSel -> Color(0x6677FF88)
                                            dark -> Color(0xFF2B3242)
                                            else -> Color(0xFF3B4457)
                                        }
                                    )
                                    .border(0.5.dp, Color(0x22000000))
                                    .clickable(enabled = !r.finished) { vm.controller.onCheckersClick(row, col) },
                                contentAlignment = Alignment.Center
                            ) {
                                if (isTarget) {
                                    Box(
                                        modifier = Modifier.size(boardSide / 26f).clip(CircleShape)
                                            .background(Color(0xAA77FF88))
                                    )
                                }
                                if (piece != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.72f)
                                            .aspectRatio(1f)
                                            .clip(CircleShape)
                                            .background(if (piece.color == "w") Color(0xFFF2E9D8) else Color(0xFF2B2620))
                                            .border(
                                                2.dp,
                                                if (piece.color == "w") Color(0xFFB8A98E) else Color(0xFF7A6A55),
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (piece.king) Text("♛", fontSize = 14.sp, color = if (piece.color == "w") Color(0xFFB8860B) else DuoColors.Gold)
                                    }
                                }
                            }
                        }
                    }
                }
              }
            }
          }

          // ===== правая колонка: инфо + кнопки + чат (скроллится только список) =====
          Column(
              modifier = Modifier.weight(0.75f).fillMaxHeight(),
              verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Сбито белых: ${r.capturedWhite}", color = DuoColors.Muted, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                Text("Сбито чёрных: ${r.capturedBlack}", color = DuoColors.Muted, fontSize = 12.sp)
            }
            val status = if (r.finished) r.reason else {
                (if (myTurn) "Ваш ход" else "Ход соперника") +
                    if (CheckersLogic.getAllCaptureMoves(toProtocolBoard(r), r.turn).isNotEmpty()) " · обязательное взятие" else ""
            }
            Text(status, color = DuoColors.Muted, fontSize = 12.sp)
            GhostButton("Новая партия", Modifier.fillMaxWidth()) { vm.controller.resetCheckers() }
            if (r.finished) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        Text(
                            when (r.winner) { "w" -> "Победили Белые"; "b" -> "Победили Чёрные"; else -> "Ничья" },
                            color = DuoColors.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp
                        )
                        Text(r.reason, color = DuoColors.Muted, fontSize = 12.sp)
                        Spacer(Modifier.height(4.dp))
                        AccentButton("Реванш", Modifier.fillMaxWidth()) { vm.controller.resetCheckers() }
                    }
                }
            }
            GlassCard(modifier = Modifier.fillMaxWidth().weight(1f)) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Text("Чат комнаты", color = DuoColors.Text, fontWeight = FontWeight.SemiBold)
                    Column(
                        modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    ) {
                        r.chat.forEach { m -> ChatBubble(m.nick, m.text, mine = m.nick == me) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DuoTextField(chat, { chat = it }, "Сообщение...", Modifier.weight(1f), onImeAction = {
                            if (chat.isNotBlank()) { vm.controller.sendCheckersChat(chat); chat = "" }
                        })
                        AccentButton("➤") {
                            if (chat.isNotBlank()) { vm.controller.sendCheckersChat(chat); chat = "" }
                        }
                    }
                }
            }
          }
        }
    }
}

private fun toProtocolBoard(r: ru.tima.duelzagadok.core.CheckersRoom): Array<Array<CheckersLogic.Piece?>> =
    Array(8) { row ->
        Array(8) { col ->
            r.board.getOrNull(row)?.getOrNull(col)?.let { CheckersLogic.Piece(it.color, it.king) }
        }
    }
