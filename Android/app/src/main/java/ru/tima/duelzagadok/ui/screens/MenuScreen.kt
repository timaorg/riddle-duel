package ru.tima.duelzagadok.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import ru.tima.duelzagadok.core.FriendItem
import ru.tima.duelzagadok.core.GameController
import ru.tima.duelzagadok.core.InviteItem
import ru.tima.duelzagadok.core.Mode
import ru.tima.duelzagadok.ui.AccentButton
import ru.tima.duelzagadok.ui.ChatBubble
import ru.tima.duelzagadok.ui.DuoScreen
import ru.tima.duelzagadok.ui.DuoTextField
import ru.tima.duelzagadok.ui.DuoViewModel
import ru.tima.duelzagadok.ui.ErrorText
import ru.tima.duelzagadok.ui.GhostButton
import ru.tima.duelzagadok.ui.GlassCard
import ru.tima.duelzagadok.ui.DuoGlassStyle
import ru.tima.duelzagadok.ui.duoGlass
import ru.tima.duelzagadok.ui.Pill
import ru.tima.duelzagadok.ui.SelectableChip
import ru.tima.duelzagadok.ui.SectionTitle
import ru.tima.duelzagadok.ui.theme.DuoColors

data class ModeMeta(val mode: Mode, val icon: String, val title: String, val desc: String)

val modeMetas = listOf(
    ModeMeta(Mode.Riddle, "🧩", "Загадки", "6 раундов, 3 попытки"),
    ModeMeta(Mode.Checkers, "♟️", "Шашки", "русские шашки"),
    ModeMeta(Mode.Words, "📝", "Слова", "цепочка по букве"),
    ModeMeta(Mode.TruthOrDare, "🍾", "Правда или действие", "бутылочка и РП"),
    ModeMeta(Mode.Watch, "🎬", "Смотреть вместе", "видео синхронно + чат")
)

@Composable
fun MenuScreen(vm: DuoViewModel) {
    val ctx = LocalContext.current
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
    var invites by remember { mutableStateOf<List<InviteItem>>(emptyList()) }
    var roomChat by remember { mutableStateOf("") }
    var level by remember { mutableStateOf("easy") }
    var duration by remember { mutableStateOf("20") }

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
        if (user == null) { friends = emptyList(); invites = emptyList(); return@LaunchedEffect }
        vm.friends.friendsFlow().collectLatest { friends = it }
    }
    LaunchedEffect(user?.uid) {
        if (user == null) return@LaunchedEffect
        vm.friends.invitesFlow().collectLatest { list ->
            invites = list
            // первое непрочитанное приглашение сразу предлагаем принять
        }
    }

    val sharedRoom = shared
    val me = vm.controller.myNick.value

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GhostButton("←") { vm.screen.value = DuoScreen.Home }
                Text("Выбор режима", fontSize = 22.sp, fontWeight = FontWeight.Black, color = DuoColors.Text)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GhostButton("Профиль") { vm.screen.value = DuoScreen.Profile }
                GhostButton("Друзья") { vm.screen.value = DuoScreen.Friends }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GhostButton("Запросы") { vm.screen.value = DuoScreen.Requests }
            GhostButton("Чат") { vm.screen.value = DuoScreen.Chat }
            GhostButton("Настройка") { vm.screen.value = DuoScreen.Settings }
        }
        if (user == null) {
            AccentButton("Войти или создать аккаунт", Modifier.fillMaxWidth()) { vm.screen.value = DuoScreen.Auth }
        } else {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AvatarView(profile?.photo ?: accountPhoto(vm), 44)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(profile?.nick?.ifEmpty { null } ?: "Игрок", color = DuoColors.Text, fontWeight = FontWeight.Bold)
                        Text(user?.email ?: "Аккаунт", color = DuoColors.Muted, fontSize = 12.sp)
                    }
                }
            }
        }
        ErrorText(wsError.ifEmpty { err })

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Комната по ключу", color = DuoColors.Text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Pill(
                        if (sharedRoom == null) "Не подключено" else if (sharedRoom.players.count { !it.isNullOrEmpty() } >= 2) "Оба в комнате" else "Ожидание 2-го",
                        color = if (connected) DuoColors.Ok else DuoColors.Muted
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DuoTextField(nick, { nick = it; vm.controller.setNick(it) }, "Ваш ник", Modifier.weight(1f))
                    AccentButton("Создать") {
                        err = ""
                        if (nick.isBlank()) { err = "Введите ник"; return@AccentButton }
                        vm.controller.pendingLevel = level
                        vm.controller.pendingDuration = duration.toIntOrNull() ?: 20
                        vm.controller.createRoom(nick, selected, level, duration.toIntOrNull() ?: 20, false)
                        vm.controller.setSharedNick(nick)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Уровень:", color = DuoColors.Muted, fontSize = 12.sp)
                    listOf("easy" to "Лёгкий", "hard" to "Сложный", "extreme" to "Экстремальный", "logic" to "На логику").forEach { (id, label) ->
                        SelectableChip(label, selected = level == id) { level = id }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Время:", color = DuoColors.Muted, fontSize = 12.sp)
                    listOf("15", "20", "30", "45", "60").forEach { sec ->
                        SelectableChip(sec, selected = duration == sec) { duration = sec }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DuoTextField(joinKey, { joinKey = it }, "Ключ комнаты", Modifier.weight(1f))
                    AccentButton("Войти") {
                        err = ""
                        if (joinKey.isBlank()) { err = "Введите ключ комнаты"; return@AccentButton }
                        vm.controller.joinRoom(joinKey, nick)
                    }
                }
                if (sharedRoom != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Ключ: ${sharedRoom.key}", color = DuoColors.Text, fontWeight = FontWeight.Bold)
                        GhostButton("Копировать") { copyToClipboard(ctx, sharedRoom.key) }
                        Text("Игроков: ${sharedRoom.players.count { !it.isNullOrEmpty() }}/2", color = DuoColors.Muted, fontSize = 12.sp)
                    }
                    GhostButton("Выйти из комнаты") {
                        vm.controller.leaveRoom()
                    }
                }
            }
        }

        if (sharedRoom != null) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SectionTitle("Чат комнаты")
                    sharedRoom.chat.takeLast(30).forEach { m ->
                        ChatBubble(m.nick, m.text, mine = m.nick == me)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DuoTextField(roomChat, { roomChat = it }, "Сообщение...", Modifier.weight(1f), onImeAction = {
                            vm.controller.sendRoomChat(roomChat); roomChat = ""
                        })
                        AccentButton("➤") { vm.controller.sendRoomChat(roomChat); roomChat = "" }
                    }
                }
            }
        }

        if (invites.isNotEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SectionTitle("Приглашения")
                    invites.forEach { inv ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("${inv.fromNick} приглашает в ${inv.roomKey}", color = DuoColors.Text, modifier = Modifier.weight(1f), fontSize = 13.sp)
                            AccentButton("Подключиться") {
                                vm.controller.acceptInvite(inv.roomKey, nick.ifEmpty { profile?.nick.orEmpty() })
                                vm.screen.value = DuoScreen.Menu
                            }
                        }
                    }
                }
            }
        }

        SectionTitle("Выберите режим")
        modeMetas.forEach { meta ->
            val isSelected = selected == meta.mode
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .duoGlass(RoundedCornerShape(16.dp), DuoGlassStyle)
                    .background(if (isSelected) Color(0x33FF8A3D) else Color.Transparent)
                    .clickable { selected = meta.mode; vm.controller.selectedMenuMode = meta.mode }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(meta.icon, fontSize = 22.sp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(meta.title, color = DuoColors.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(meta.desc, color = DuoColors.Muted, fontSize = 12.sp)
                }
                val active = modeInProgress(vm, meta.mode)
                Column(horizontalAlignment = Alignment.End) {
                    Text(if (isSelected) "выбрано" else "выбрать", color = if (isSelected) DuoColors.Accent else DuoColors.Muted, fontSize = 12.sp)
                    if (active) Text("идёт", color = DuoColors.Ok, fontSize = 11.sp)
                }
            }
        }
        val continueMode = modeInProgress(vm, selected)
        AccentButton(if (continueMode) "Продолжить «${modeMetas.first { it.mode == selected }.title}»" else "Играть", Modifier.fillMaxWidth()) {
            val key = sharedRoom?.key
            if (key == null) {
                // если комнаты нет — создаём и запускаем
                val n = nick.ifEmpty { profile?.nick.orEmpty() }.ifEmpty { "Игрок 1" }
                vm.controller.pendingLevel = level
                vm.controller.pendingDuration = duration.toIntOrNull() ?: 20
                vm.controller.createRoom(n, selected, level, duration.toIntOrNull() ?: 20, launchRiddle = selected == Mode.Riddle)
                if (selected != Mode.Riddle) {
                    vm.controller.selectMode(selected)
                }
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
        if (friends.isNotEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    SectionTitle("Мои друзья")
                    friends.take(8).forEach { f ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AvatarView(f.photo, 32)
                            Text(f.nick.ifEmpty { "Игрок" }, color = DuoColors.Text, modifier = Modifier.weight(1f))
                            GhostButton("Пригласить") {
                                val key = sharedRoom?.key.orEmpty()
                                if (key.isEmpty()) { err = "Создайте комнату, чтобы пригласить"; return@GhostButton }
                                scope.launch {
                                    runCatching {
                                        vm.friends.inviteFriend(f.uid, key, profile?.nick ?: vm.account.displayName(), vm.account.photo())
                                    }.onSuccess { err = "Приглашение отправлено в комнату $key" }
                                        .onFailure { err = "Не удалось пригласить" }
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

private fun modeInProgress(vm: DuoViewModel, mode: Mode): Boolean = when (mode) {
    Mode.Riddle -> vm.controller.riddle.value != null && vm.controller.riddle.value?.finished == false
    Mode.Checkers -> vm.controller.checkers.value != null && vm.controller.checkers.value?.finished == false
    Mode.Words -> vm.controller.words.value != null
    Mode.TruthOrDare -> vm.controller.tod.value != null
    Mode.Watch -> vm.controller.watch.value != null
}

private fun accountPhoto(vm: DuoViewModel): String = vm.account.photo()

private fun copyToClipboard(ctx: android.content.Context, text: String) {
    val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
    cm.setPrimaryClip(android.content.ClipData.newPlainText("room", text))
}
