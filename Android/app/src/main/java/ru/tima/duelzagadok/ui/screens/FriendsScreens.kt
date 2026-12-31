package ru.tima.duelzagadok.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import ru.tima.duelzagadok.core.AccountRepository
import ru.tima.duelzagadok.core.ChatMessageItem
import ru.tima.duelzagadok.core.FriendItem
import ru.tima.duelzagadok.core.FriendRequestItem
import ru.tima.duelzagadok.core.FriendsRepository
import ru.tima.duelzagadok.core.InviteItem
import ru.tima.duelzagadok.ui.AccentButton
import ru.tima.duelzagadok.ui.ChatBubble
import ru.tima.duelzagadok.ui.DuoTextField
import ru.tima.duelzagadok.ui.ErrorText
import ru.tima.duelzagadok.ui.GhostButton
import ru.tima.duelzagadok.ui.GlassCard
import ru.tima.duelzagadok.ui.HubBackground
import androidx.compose.foundation.layout.Box
import ru.tima.duelzagadok.ui.SectionTitle
import ru.tima.duelzagadok.ui.TopBar
import ru.tima.duelzagadok.ui.theme.DuoColors
import ru.tima.duelzagadok.ui.DuoGlassPanelStyle
import ru.tima.duelzagadok.ui.DuoGlassStyle
import ru.tima.duelzagadok.ui.duoGlass
import ru.tima.duelzagadok.ui.DuoScreen

@Composable
fun FriendsScreen(
    account: AccountRepository,
    friends: FriendsRepository,
    onBack: () -> Unit,
    onOpenChat: (FriendItem) -> Unit,
    currentRoomKey: String,
    onInvited: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val user by account.user.collectAsState()
    val profile by account.profile.collectAsState()
    var list by remember { mutableStateOf<List<FriendItem>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(user?.uid) {
        if (user == null) { list = emptyList(); return@LaunchedEffect }
        friends.friendsFlow().collectLatest { list = it }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        TopBar("Друзья", onBack = onBack)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DuoTextField(query, { query = it }, "Ник, юзернейм или ID друга", Modifier.weight(1f))
            AccentButton("Добавить", enabled = !busy) {
                if (user == null) { error = "Сначала войдите в аккаунт"; return@AccentButton }
                if (query.isBlank()) { error = "Введите ник, юзернейм или ID"; return@AccentButton }
                busy = true; error = ""
                scope.launch {
                    runCatching {
                        friends.addFriend(
                            query,
                            profile?.nick ?: account.displayName(),
                            profile?.username.orEmpty(),
                            account.photo()
                        )
                    }.onSuccess {
                        query = ""
                        error = "Заявка отправлена"
                    }.onFailure { error = it.message ?: "Не удалось отправить заявку" }
                    busy = false
                }
            }
        }
        ErrorText(error)
        Spacer(Modifier.height(8.dp))
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                SectionTitle("Мои друзья")
                if (user == null) Text("Войдите, чтобы добавить друзей", color = DuoColors.Muted)
                else if (list.isEmpty()) Text("Нет друзей", color = DuoColors.Muted)
                list.forEach { f ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AvatarView(f.photo, 40)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(f.nick.ifEmpty { "Игрок" }, color = DuoColors.Text, fontWeight = FontWeight.SemiBold)
                            Text(if (f.username.isNotEmpty()) "@${f.username}" else "в друзьях", color = DuoColors.Muted, fontSize = 12.sp)
                        }
                        GhostButton("Пригласить") {
                            scope.launch {
                                val key = currentRoomKey
                                if (key.isEmpty()) { error = "Откройте раздел «Лобби», чтобы пригласить"; return@launch }
                                runCatching {
                                    friends.inviteFriend(f.uid, key, profile?.nick ?: account.displayName(), account.photo())
                                }.onSuccess { error = "Приглашение отправлено в комнату $key"; onInvited(f.uid) }
                                    .onFailure { error = it.message ?: "Не удалось пригласить" }
                            }
                        }
                        GhostButton("Чат") { onOpenChat(f) }
                        GhostButton("✕") {
                            scope.launch { runCatching { friends.removeFriend(f.uid) } }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
fun RequestsScreen(
    account: AccountRepository,
    friends: FriendsRepository,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val user by account.user.collectAsState()
    val profile by account.profile.collectAsState()
    var list by remember { mutableStateOf<List<FriendRequestItem>>(emptyList()) }
    var error by remember { mutableStateOf("") }

    LaunchedEffect(user?.uid) {
        if (user == null) { list = emptyList(); return@LaunchedEffect }
        friends.incomingRequestsFlow().collectLatest { list = it }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        TopBar("Запросы", onBack = onBack)
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                SectionTitle("Входящие заявки в друзья")
                ErrorText(error)
                if (user == null) Text("Войдите, чтобы видеть заявки", color = DuoColors.Muted)
                else if (list.isEmpty()) Text("Заявок нет", color = DuoColors.Muted)
                list.forEach { r ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AvatarView(r.photo, 40)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(r.nick.ifEmpty { "Игрок" }, color = DuoColors.Text, fontWeight = FontWeight.SemiBold)
                            Text(if (r.username.isNotEmpty()) "@${r.username}" else "хочет добавиться в друзья", color = DuoColors.Muted, fontSize = 12.sp)
                        }
                        AccentButton("Принять") {
                            scope.launch {
                                runCatching {
                                    friends.acceptFriend(
                                        r, profile?.nick ?: account.displayName(),
                                        account.photo(), profile?.username.orEmpty()
                                    )
                                }.onFailure { error = "Не удалось принять" }
                            }
                        }
                        GhostButton("Отклонить") {
                            scope.launch { runCatching { friends.rejectFriend(r) } }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
fun ChatScreen(
    account: AccountRepository,
    friends: FriendsRepository,
    friend: FriendItem?,
    onBack: () -> Unit,
    onPickFriend: (FriendItem?) -> Unit,
    onNavigate: (DuoScreen) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val user by account.user.collectAsState()
    val profile by account.profile.collectAsState()
    var friendsList by remember { mutableStateOf<List<FriendItem>>(emptyList()) }
    var messages by remember { mutableStateOf<List<ChatMessageItem>>(emptyList()) }
    var input by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(user?.uid) {
        if (user == null) return@LaunchedEffect
        friends.friendsFlow().collectLatest { friendsList = it }
    }
    LaunchedEffect(friend?.uid) {
        if (friend == null) { messages = emptyList(); return@LaunchedEffect }
        friends.chatFlow(friend.uid).collectLatest { messages = it }
    }
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Row(modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp)) {
        // ===== ЛЕВЫЙ РЕЙЛ РАЗДЕЛОВ =====
        Column(
            modifier = Modifier
                .width(88.dp)
                .fillMaxHeight()
                .duoGlass(RoundedCornerShape(20.dp), DuoGlassPanelStyle)
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(20.dp))
                .padding(vertical = 8.dp, horizontal = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            RailItem(Icons.Filled.PlayArrow, "Играть") { onNavigate(DuoScreen.Home) }
            RailItem(Icons.Filled.Person, "Профиль") { onNavigate(DuoScreen.Profile) }
            RailItem(Icons.Filled.People, "Друзья") { onNavigate(DuoScreen.Friends) }
            RailItem(Icons.Filled.Email, "Запросы") { onNavigate(DuoScreen.Requests) }
            RailItem(Icons.Filled.Groups, "Лобби") { onNavigate(DuoScreen.Menu) }
            RailItem(Icons.Filled.Checkroom, "Гардероб") { onNavigate(DuoScreen.Wardrobe) }
            RailItem(Icons.Outlined.ChatBubbleOutline, "Чат", selected = true) { }
            RailItem(Icons.Filled.Settings, "Настройка") { onNavigate(DuoScreen.Settings) }
        }
        Spacer(Modifier.width(12.dp))

        // ===== ЛЕВАЯ ПЛАШКА: СПИСОК ДРУЗЕЙ-ДИАЛОГОВ =====
        Column(
            modifier = Modifier
                .width(260.dp)
                .fillMaxHeight()
                .duoGlass(RoundedCornerShape(18.dp), DuoGlassStyle)
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
                .padding(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Мои друзья", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.weight(1f))
                Text("+${friendsList.size}", color = Color(0xFF9FB6FF), fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(Modifier.height(6.dp))
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (friendsList.isEmpty()) {
                    item { Text("Друзей пока нет", color = DuoColors.Muted, fontSize = 12.sp) }
                }
                items(friendsList) { f ->
                    val active = friend?.uid == f.uid
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) Color(0x33FFFFFF) else Color.Transparent)
                            .clickable { onPickFriend(f) }
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AvatarView(f.photo, 34)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                f.nick.ifEmpty { "Игрок" },
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                if (f.username.isNotEmpty()) "@${f.username}" else "в друзьях",
                                color = DuoColors.Muted,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.width(12.dp))

        // ===== ПРАВАЯ ЧАСТЬ: ЧАТ ИЛИ ПУСТО ДО ВЫБОРА ДРУГА =====
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .duoGlass(RoundedCornerShape(18.dp), DuoGlassStyle)
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
        ) {
            if (friend == null) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Выберите диалог, чтобы\nначать переписку",
                        color = Color(0xFFD6DBF5),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        "Нажмите на друга в панели слева — и здесь появится история сообщений.",
                        color = DuoColors.Muted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AvatarView(friend.photo, 34)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(friend.nick.ifEmpty { "Игрок" }, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(
                                if (friend.username.isNotEmpty()) "@${friend.username}" else "в друзьях",
                                color = DuoColors.Muted,
                                fontSize = 11.sp
                            )
                        }
                        GhostButton("Назад") { onPickFriend(null) }
                    }
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), state = listState) {
                        items(messages) { m ->
                            ChatBubble(m.nick, m.text, mine = m.uid == user?.uid)
                        }
                    }
                    ErrorText(error)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DuoTextField(input, { input = it }, "Написать сообщение...", Modifier.weight(1f), onImeAction = {
                            sendChat(scope, friends, account, profile?.nick, friend.uid, input) { input = ""; error = it }
                        })
                        AccentButton("Отправить") {
                            sendChat(scope, friends, account, profile?.nick, friend.uid, input) { input = ""; error = it }
                        }
                    }
                }
            }
        }
    }
}

private fun sendChat(
    scope: kotlinx.coroutines.CoroutineScope,
    friends: FriendsRepository,
    account: AccountRepository,
    nick: String?,
    friendUid: String,
    raw: String,
    onResult: (String) -> Unit
) {
    val text = raw.trim()
    if (text.isEmpty()) return
    scope.launch {
        runCatching { friends.sendFriendChat(friendUid, nick ?: account.displayName(), text) }
            .onSuccess { onResult("") }
            .onFailure { onResult(it.message ?: "Не удалось отправить") }
    }
}

@Composable
private fun RailItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .duoGlass(RoundedCornerShape(14.dp), ru.tima.duelzagadok.ui.DuoGlassChipStyle)
            .background(if (selected) Color(0x443B5BD6) else Color.Transparent)
            .border(
                if (selected) 1.dp else 0.dp,
                if (selected) Color(0x669AA8FF) else Color.Transparent,
                RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) Color(0xFFDDE3FF) else Color(0xFFB9BFD9),
            modifier = Modifier.size(24.dp)
        )
        Text(
            label,
            color = if (selected) Color(0xFFE8ECFF) else Color(0xFFB9BFD9),
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
    }
}
