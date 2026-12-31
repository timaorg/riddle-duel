package ru.tima.duelzagadok.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.text.font.FontWeight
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
        HubBackground()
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
                                if (key.isEmpty()) { error = "Создайте комнату в меню, чтобы пригласить"; return@launch }
                                runCatching {
                                    friends.inviteFriend(f.uid, key, profile?.nick ?: account.displayName(), account.photo())
                                }.onSuccess { error = "Приглашение отправлено в комнату $key"; onInvited(f.uid) }
                                    .onFailure { error = "Не удалось пригласить" }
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
        HubBackground()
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
    onPickFriend: (FriendItem?) -> Unit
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

    Box(modifier = Modifier.fillMaxSize()) {
        HubBackground()
        Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
        TopBar("Чат друзей", onBack = onBack, trailing = {
            if (friend != null) GhostButton("Сменить") { onPickFriend(null) }
        })
        if (friend == null) {
            Text("Выберите друга", color = DuoColors.Muted)
            Spacer(Modifier.height(8.dp))
            friendsList.forEach { f ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(DuoColors.Card)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AvatarView(f.photo, 36)
                    Text(f.nick.ifEmpty { "Игрок" }, color = DuoColors.Text, modifier = Modifier.weight(1f))
                    AccentButton("Открыть") { onPickFriend(f) }
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AvatarView(friend.photo, 32)
                Text("Чат с ${friend.nick.ifEmpty { "другом" }}", color = DuoColors.Text, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(6.dp))
            LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth(), state = listState) {
                items(messages) { m ->
                    ChatBubble(m.nick, m.text, mine = m.uid == user?.uid)
                }
            }
            ErrorText(error)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DuoTextField(input, { input = it }, "Сообщение...", Modifier.weight(1f), onImeAction = {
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
