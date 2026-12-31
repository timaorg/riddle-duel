package ru.tima.duelzagadok.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import ru.tima.duelzagadok.core.FriendItem
import ru.tima.duelzagadok.core.Mode
import ru.tima.duelzagadok.ui.AccentButton
import ru.tima.duelzagadok.ui.ChatBubble
import ru.tima.duelzagadok.ui.DuoScreen
import ru.tima.duelzagadok.ui.DuoTextField
import ru.tima.duelzagadok.ui.DuoViewModel
import ru.tima.duelzagadok.ui.ErrorText
import ru.tima.duelzagadok.ui.GhostButton
import ru.tima.duelzagadok.ui.HubBackground
import ru.tima.duelzagadok.ui.ReadyGlassPanel
import ru.tima.duelzagadok.ui.DuoGlassChipStyle
import ru.tima.duelzagadok.ui.DuoGlassStyle
import ru.tima.duelzagadok.ui.DuoGlassPanelStyle
import ru.tima.duelzagadok.ui.duoGlass
import ru.tima.duelzagadok.ui.theme.DuoColors

private val hubBg = Color(0x3312182E)
private val hubBorder = Color(0x33FFFFFF)
private val hubAccent = Color(0xFF9FB6FF)
private val hubGreen = Color(0xFF2ED46B)

@Composable
fun HubScreen(vm: DuoViewModel) {
    val scope = rememberCoroutineScope()
    val user by vm.account.user.collectAsState()
    val profile by vm.account.profile.collectAsState()
    val shared by vm.controller.shared.collectAsState()
    val connected by vm.controller.connected.collectAsState()
    val wsError by vm.controller.wsError.collectAsState()
    var selected by remember { mutableStateOf(vm.controller.selectedMenuMode) }
    var nick by remember { mutableStateOf("") }
    var joinKey by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var friends by remember { mutableStateOf<List<FriendItem>>(emptyList()) }
    var roomChat by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        nick = vm.controller.myNick.value.ifEmpty {
            profile?.nick?.ifEmpty { null } ?: vm.account.displayName().ifEmpty { vm.store.lastNick() }
        }
    }
    LaunchedEffect(profile) {
        val p = profile?.nick.orEmpty()
        if (p.isNotEmpty() && nick.isEmpty()) nick = p
    }
    LaunchedEffect(user?.uid) {
        if (user == null) { friends = emptyList(); return@LaunchedEffect }
        vm.friends.friendsFlow().collectLatest { friends = it }
    }

    val sharedRoom = shared
    val me = vm.controller.myNick.value

    Box(modifier = Modifier.fillMaxSize()) {
        Row(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            // ===== левый рейл =====
            Column(
                modifier = Modifier
                    .width(64.dp)
                    .fillMaxSize()
                    .duoGlass(RoundedCornerShape(18.dp), DuoGlassPanelStyle)
                    .border(1.dp, hubBorder, RoundedCornerShape(18.dp))
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RailButton("▶", "Играть", true) { vm.screen.value = DuoScreen.Menu }
                RailButton("👤", "Профиль", false) { vm.screen.value = DuoScreen.Profile }
                RailButton("👥", "Друзья", false) { vm.screen.value = DuoScreen.Friends }
                RailButton("✉", "Запросы", false) { vm.screen.value = DuoScreen.Requests }
                RailButton("💬", "Чат", false) { vm.screen.value = DuoScreen.Chat }
                RailButton("⚙", "Настройка", false) { vm.screen.value = DuoScreen.Settings }
            }
            Spacer(Modifier.width(10.dp))

            // ===== центр: карточки режимов =====
            Column(modifier = Modifier.weight(1.55f).fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("ВЫБЕРИТЕ РЕЖИМ", color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp, letterSpacing = 1.sp)
                    Spacer(Modifier.weight(1f))
                    if (sharedRoom != null) {
                        val cnt = sharedRoom.players.count { !it.isNullOrEmpty() }
                        PillSmall("Комната ${sharedRoom.key} · $cnt/2")
                        GhostButton("Выйти из комнаты") {
                            vm.controller.leaveRoom()
                            err = "Сессия комнаты завершена"
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val metas = modeMetas
                    for (i in metas.indices step 2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            ModeCard(metas[i], metas[i].mode == selected, modeInProgress(vm, metas[i].mode)) {
                                selected = metas[i].mode
                                vm.controller.selectedMenuMode = metas[i].mode
                            }
                            if (i + 1 < metas.size) {
                                ModeCard(metas[i + 1], metas[i + 1].mode == selected, modeInProgress(vm, metas[i + 1].mode)) {
                                    selected = metas[i + 1].mode
                                    vm.controller.selectedMenuMode = metas[i + 1].mode
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReadyGlassPanel(modifier = Modifier.weight(1f)) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Комната по ключу", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                Spacer(Modifier.weight(1f))
                                Text(if (connected) "онлайн" else "офлайн", color = if (connected) hubGreen else DuoColors.Muted, fontSize = 10.sp)
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DuoTextField(nick, { nick = it; vm.controller.setNick(it) }, "Ваш ник", Modifier.weight(1f))
                                AccentButton("Создать") {
                                    err = ""
                                    if (nick.isBlank()) { err = "Введите ник"; return@AccentButton }
                                    vm.controller.createRoom(nick, selected, "easy", 20, launchRiddle = false)
                                    vm.controller.setSharedNick(nick)
                                }
                                DuoTextField(joinKey, { joinKey = it }, "Ключ", Modifier.width(110.dp))
                                AccentButton("Войти") {
                                    err = ""
                                    if (joinKey.isBlank()) { err = "Введите ключ"; return@AccentButton }
                                    vm.controller.joinRoom(joinKey, nick)
                                }
                            }
                            if (sharedRoom != null) {
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Чат комнаты", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
                                }
                                sharedRoom.chat.takeLast(3).forEach { m -> ChatBubble(m.nick, m.text, mine = m.nick == me) }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    DuoTextField(roomChat, { roomChat = it }, "Сообщение...", Modifier.weight(1f), onImeAction = {
                                        vm.controller.sendRoomChat(roomChat); roomChat = ""
                                    })
                                    AccentButton("➤") { vm.controller.sendRoomChat(roomChat); roomChat = "" }
                                }
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val continueMode = modeInProgress(vm, selected)
                        AccentButton(
                            if (continueMode) "ПРОДОЛЖИТЬ" else "ИГРАТЬ",
                            Modifier.width(220.dp)
                        ) {
                            val key = sharedRoom?.key
                            if (key == null) {
                                val n = nick.ifEmpty { profile?.nick.orEmpty() }.ifEmpty { "Игрок 1" }
                                vm.controller.createRoom(n, selected, "easy", 20, launchRiddle = selected == Mode.Riddle)
                                if (selected != Mode.Riddle) vm.controller.selectMode(selected)
                            } else {
                                vm.controller.selectMode(selected)
                            }
                            vm.screen.value = when (selected) {
                                Mode.Riddle -> DuoScreen.Game
                                Mode.Checkers -> DuoScreen.Checkers
                                Mode.Words -> DuoScreen.Words
                                Mode.TruthOrDare -> DuoScreen.TruthOrDare
                                Mode.Watch -> DuoScreen.Watch
                            }
                        }
                        ErrorText(err.ifEmpty { wsError })
                    }
                }
            }
            Spacer(Modifier.width(10.dp))

            // ===== право: профиль, друзья, чат =====
            Column(
                modifier = Modifier.weight(0.85f).fillMaxSize()
                    .duoGlass(RoundedCornerShape(18.dp), DuoGlassPanelStyle)
                    .border(1.dp, hubBorder, RoundedCornerShape(18.dp)).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AvatarView(profile?.photo ?: user?.photoUrl?.toString().orEmpty(), 44)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile?.nick?.ifEmpty { null } ?: user?.displayName ?: "Гость", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(if (user != null) (user?.email ?: "Аккаунт") else "Войдите в аккаунт", color = DuoColors.Muted, fontSize = 11.sp)
                    }
                    if (user == null) AccentButton("Войти") { vm.screen.value = DuoScreen.Auth }
                }
                Row {
                    TabButton("ДРУЗЬЯ", tab == 0) { tab = 0 }
                    TabButton("ЧАТ КОМНАТЫ", tab == 1) { tab = 1 }
                }
                if (tab == 0) {
                    Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (friends.isEmpty()) {
                            Text("Друзей пока нет", color = DuoColors.Muted, fontSize = 12.sp)
                        }
                        friends.take(12).forEach { f ->
                            Row(
                                modifier = Modifier.fillMaxWidth().duoGlass(RoundedCornerShape(12.dp), DuoGlassChipStyle).padding(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AvatarView(f.photo, 32)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(f.nick.ifEmpty { "Игрок" }, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text(if (f.username.isNotEmpty()) "@${f.username}" else "в друзьях", color = DuoColors.Muted, fontSize = 11.sp)
                                }
                                GhostButton("Пригл.") {
                                    val key = sharedRoom?.key.orEmpty()
                                    if (key.isEmpty()) { err = "Создайте комнату"; return@GhostButton }
                                    scope.launch {
                                        runCatching { vm.friends.inviteFriend(f.uid, key, profile?.nick ?: vm.account.displayName(), vm.account.photo()) }
                                    }
                                }
                            }
                        }
                    }
                    AccentButton("+ Найти друзей", Modifier.fillMaxWidth()) { vm.screen.value = DuoScreen.Friends }
                } else {
                    Column(modifier = Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        val chat = sharedRoom?.chat.orEmpty()
                        if (chat.isEmpty()) Text("Создайте комнату, чтобы общаться", color = DuoColors.Muted, fontSize = 12.sp)
                        chat.takeLast(40).forEach { m -> ChatBubble(m.nick, m.text, mine = m.nick == me) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DuoTextField(roomChat, { roomChat = it }, "Написать сообщение...", Modifier.weight(1f), onImeAction = {
                            vm.controller.sendRoomChat(roomChat); roomChat = ""
                        })
                        AccentButton("➤") { vm.controller.sendRoomChat(roomChat); roomChat = "" }
                    }
                }
            }
        }
    }
}

private fun modeInProgress(vm: DuoViewModel, mode: Mode): Boolean = when (mode) {
    Mode.Riddle -> vm.controller.riddle.value != null && vm.controller.riddle.value?.finished == false
    Mode.Checkers -> vm.controller.checkers.value != null && vm.controller.checkers.value?.finished == false
    Mode.Words -> vm.controller.words.value != null
    Mode.TruthOrDare -> vm.controller.tod.value != null
    Mode.Watch -> vm.controller.watch.value != null
}

@Composable
private fun RailButton(icon: String, label: String, active: Boolean, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .duoGlass(RoundedCornerShape(12.dp), DuoGlassChipStyle)
            .background(if (active) Color(0x33FFFFFF) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(icon, fontSize = 18.sp, color = Color.White)
        Text(label, fontSize = 8.sp, color = if (active) Color.White else DuoColors.Muted)
    }
}

@Composable
private fun RowScope.ModeCard(meta: ModeMeta, selected: Boolean, active: Boolean, onClick: () -> Unit) {
    val grad = when (meta.mode) {
        Mode.Riddle -> listOf(Color(0xCC2B3A6B), Color(0xCC1A2240))
        Mode.Checkers -> listOf(Color(0xCC3A2B5B), Color(0xCC1E1730))
        Mode.Words -> listOf(Color(0xCC1F4B4B), Color(0xCC142B2B))
        Mode.TruthOrDare -> listOf(Color(0xCC5B2B3A), Color(0xCC2B1420))
        Mode.Watch -> listOf(Color(0xCC2B5B7A), Color(0xCC142A3A))
    }
    Box(
        modifier = Modifier
            .weight(1f)
            .height(104.dp)
            .duoGlass(RoundedCornerShape(14.dp), DuoGlassStyle)
            .background(Brush.linearGradient(grad.map { it.copy(alpha = 0.55f) }))
            .border(
                if (selected) 2.dp else 1.dp,
                if (selected) Color(0xFF9FB6FF) else hubBorder,
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        if (active) {
            Box(
                modifier = Modifier.align(Alignment.TopEnd).clip(RoundedCornerShape(999.dp))
                    .background(hubGreen).padding(horizontal = 6.dp, vertical = 2.dp)
            ) { Text("идёт", color = Color(0xFF06210D), fontSize = 9.sp, fontWeight = FontWeight.Bold) }
        }
        Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Text(meta.icon, fontSize = 22.sp)
            Text(meta.title.uppercase(), color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp)
            Text(meta.desc, color = Color(0xFFC8CFF5), fontSize = 9.sp)
        }
    }
}

@Composable
private fun TabButton(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(end = 6.dp)
            .duoGlass(RoundedCornerShape(10.dp), DuoGlassChipStyle)
            .background(if (active) Color(0x33FFFFFF) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) { Text(label, color = if (active) Color.White else DuoColors.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun PillSmall(text: String) {
    Box(
        modifier = Modifier.duoGlass(RoundedCornerShape(999.dp), DuoGlassChipStyle).padding(horizontal = 8.dp, vertical = 4.dp)
    ) { Text(text, color = DuoColors.Muted, fontSize = 10.sp) }
}
