package ru.tima.duelzagadok.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExitToApp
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ru.tima.duelzagadok.core.FriendItem
import ru.tima.duelzagadok.core.InviteItem
import ru.tima.duelzagadok.core.Mode
import ru.tima.duelzagadok.ui.AccentButton
import ru.tima.duelzagadok.ui.DuoGlassChipStyle
import ru.tima.duelzagadok.ui.DuoGlassPanelStyle
import ru.tima.duelzagadok.ui.DuoGlassStyle
import ru.tima.duelzagadok.ui.DuoScreen
import ru.tima.duelzagadok.ui.DuoViewModel
import ru.tima.duelzagadok.ui.ErrorText
import ru.tima.duelzagadok.ui.duoGlass

private val panelBorder = Color(0x33FFFFFF)
private val hubViolet = Color(0xFF9FB6FF)
private val lobbyGreenTop = Color(0xFF3CE873)
private val lobbyGreenBottom = Color(0xFF19B44F)

/**
 * Лобби: слева рейл и панель друзей, в центре 3D-питомцы игроков
 * (хозяин и гость рядом), снизу чат комнаты, справа смена режима и «ИГРАТЬ».
 * Вход в комнату — только по приглашению, ключ нигде не показывается.
 */
@Composable
fun HubScreen(vm: DuoViewModel) {
    val scope = rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val user by vm.account.user.collectAsState()
    val profile by vm.account.profile.collectAsState()
    val shared by vm.controller.shared.collectAsState()
    val wsError by vm.controller.wsError.collectAsState()
    val chosenMode by vm.controller.chosenMode.collectAsState()
    val chosenPet by vm.controller.chosenPet.collectAsState()
    val chosenPetAnim by vm.controller.chosenPetAnim.collectAsState()
    val chosenPetOutfit by vm.controller.chosenPetOutfit.collectAsState()
    val myRole by vm.controller.myRole.collectAsState()
    var friends by remember { mutableStateOf<List<FriendItem>>(emptyList()) }
    var invites by remember { mutableStateOf<List<InviteItem>>(emptyList()) }
    var roomChat by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var lastTapAt by remember { mutableStateOf(0L) }

    val nick = profile?.nick?.ifEmpty { null } ?: user?.displayName ?: vm.store.lastNick().ifEmpty { "Игрок" }
    val myPhoto = profile?.photo ?: user?.photoUrl?.toString().orEmpty()

    LaunchedEffect(user?.uid) {
        if (user == null) { friends = emptyList(); invites = emptyList(); return@LaunchedEffect }
        vm.friends.friendsFlow().collectLatest { friends = it }
    }
    LaunchedEffect(user?.uid) {
        if (user == null) return@LaunchedEffect
        vm.friends.invitesFlow().collectLatest { invites = it }
    }

    // Вход в комнату — только по приглашению: гость уже имеет ключ комнаты.
    // Если комнаты нет и ключа нет — хозяин сам создаёт её, чтобы приглашать.
    LaunchedEffect(myRole, shared) {
        if (shared == null && (myRole == 0 || vm.controller.sharedKey.isEmpty())) {
            val n = vm.controller.myNick.value.ifEmpty { nick }
            vm.controller.createRoom(n, chosenMode ?: Mode.Riddle, "easy", 20, launchRiddle = false)
            vm.controller.choosePet(chosenPet.ifEmpty { "cat" })
        }
    }

    // Гость: если состояние лобби так и не пришло, периодически просим хозяина
    // прислать его ещё раз (потеря hello/рассинхрон после переподключения).
    LaunchedEffect(myRole, shared) {
        if (myRole == 1 && shared == null) {
            while (shared == null) {
                delay(2000)
                vm.controller.requestRoomState()
            }
        }
    }

    // Гость сообщает свой питомец хосту, как только получил комнату.
    LaunchedEffect(myRole, shared?.key) {
        if (myRole == 1 && shared != null) {
            vm.controller.choosePet(chosenPet.ifEmpty { "cat" })
            vm.controller.choosePetAnim(chosenPetAnim.ifEmpty { "idle" })
            vm.controller.choosePetOutfit(chosenPetOutfit)
        }
    }

    // Питомцы на сцене: хозяин слева, гость справа. У гостя — хозяин слева,
    // а свой питомец справа. Пока данных о втором игроке нет — один питомец.
    val hostPetId = shared?.pets?.getOrNull(0)?.takeIf { it.isNotEmpty() } ?: chosenPet
    val guestPetId = shared?.pets?.getOrNull(1)?.takeIf { it.isNotEmpty() }
    val hostAnim = shared?.petAnims?.getOrNull(0)?.takeIf { it.isNotEmpty() } ?: chosenPetAnim
    val guestAnim = shared?.petAnims?.getOrNull(1)?.takeIf { it.isNotEmpty() } ?: "idle"
    val hostOutfit = shared?.petOutfits?.getOrNull(0) ?: chosenPetOutfit
    val guestOutfit = shared?.petOutfits?.getOrNull(1) ?: ""
    val guestNick = shared?.players?.getOrNull(1)?.takeIf { it.isNotEmpty() }
    val hostNick = shared?.players?.getOrNull(0)?.takeIf { it.isNotEmpty() } ?: nick
    val guestPresent = shared != null && guestNick != null
    val stages = remember(
        shared?.key, myRole, hostPetId, guestPetId, chosenPet, guestPresent,
        hostAnim, guestAnim, hostOutfit, guestOutfit, chosenPetAnim, chosenPetOutfit
    ) {
        when {
            guestPetId != null -> listOf(
                // Компактно: хозяин слева, гость справа, не перекрывают друг друга.
                StagePet(
                    PetKind.byId(hostPetId), x = -0.20f, scale = 0.38f,
                    anim = hostAnim, outfit = hostOutfit
                ),
                StagePet(
                    PetKind.byId(guestPetId), x = 0.20f, scale = 0.38f,
                    anim = guestAnim, outfit = guestOutfit
                )
            )
            else -> listOf(
                StagePet(
                    PetKind.byId(if (myRole == 1) hostPetId else chosenPet), x = 0f, scale = 0.55f,
                    anim = if (myRole == 1) hostAnim else chosenPetAnim,
                    outfit = if (myRole == 1) hostOutfit else chosenPetOutfit
                )
            )
        }
    }

    fun invite(f: FriendItem) {
        scope.launch {
            err = ""
            var key = vm.controller.shared.value?.key.orEmpty()
            if (key.isEmpty()) {
                vm.controller.createRoom(nick, chosenMode ?: Mode.Riddle, "easy", 20, launchRiddle = false)
                key = vm.controller.shared.value?.key.orEmpty()
            }
            if (key.isEmpty()) { err = "Не удалось создать комнату"; return@launch }
            runCatching { vm.friends.inviteFriend(f.uid, key, nick, myPhoto) }
                .onSuccess { err = "Приглашение отправлено" }
                .onFailure { err = it.message ?: "Не удалось пригласить" }
        }
    }

    fun join(inv: InviteItem) {
        err = ""
        vm.controller.acceptInvite(inv.roomKey, nick)
        vm.go(DuoScreen.Menu)
        scope.launch {
            runCatching { vm.friends.dismissInvite(inv.from) }
        }
    }

    fun play() {
        err = ""
        var key = vm.controller.shared.value?.key.orEmpty()
        if (key.isEmpty() && myRole == 0) {
            vm.controller.createRoom(nick, chosenMode ?: Mode.Riddle, "easy", 20, launchRiddle = false)
        }
        val mode = shared?.selectedMode?.let { id -> Mode.entries.firstOrNull { it.id == id } } ?: chosenMode
        if (mode == null) {
            vm.modeSelectReturn.value = DuoScreen.Menu
            vm.go(DuoScreen.SelectMode)
            return
        }
        vm.controller.selectMode(mode)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 3D-питомцы в центре лобби, за панелями.
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Pet3DView(
                stage = stages,
                modifier = Modifier.fillMaxSize()
            )
        }
        // Зона клика по питомцам — только центральная часть, чтобы не задевать панели.
        // 1 тап — реакция и смена танца, 2 тапа за 1.5 с — смена своего питомца.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 300.dp, end = 215.dp)
                .pointerInput(chosenPet, myRole, guestPetId) {
                    detectTapGestures {
                        val now = System.currentTimeMillis()
                        if (now - lastTapAt <= 1500L) {
                            lastTapAt = 0L
                            val next = PetKind.entries[(PetKind.byId(chosenPet).ordinal + 1) % PetKind.entries.size]
                            vm.controller.choosePet(next.id)
                        } else {
                            lastTapAt = now
                            val slot = if (myRole == 1 && guestPetId != null) 1 else 0
                            petTap(slot)
                        }
                    }
                }
        )

        Row(modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp)) {
            // ===== ЛЕВЫЙ РЕЙЛ =====
            Column(
                modifier = Modifier
                    .width(76.dp)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .duoGlass(RoundedCornerShape(20.dp), DuoGlassPanelStyle)
                    .border(1.dp, panelBorder, RoundedCornerShape(20.dp))
                    .padding(vertical = 6.dp, horizontal = 5.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                LobbyRailItem(Icons.Filled.PlayArrow, "Играть") { vm.go(DuoScreen.Home) }
                LobbyRailItem(Icons.Filled.Person, "Профиль") { vm.go(DuoScreen.Profile) }
                LobbyRailItem(Icons.Filled.People, "Друзья") { vm.go(DuoScreen.Friends) }
                LobbyRailItem(Icons.Filled.Email, "Запросы") { vm.go(DuoScreen.Requests) }
                LobbyRailItem(Icons.Filled.Groups, "Лобби", selected = true) { vm.go(DuoScreen.Menu) }
                LobbyRailItem(Icons.Outlined.ChatBubbleOutline, "Чат") { vm.go(DuoScreen.Chat) }
                LobbyRailItem(Icons.Filled.Checkroom, "Гардероб") { vm.go(DuoScreen.Wardrobe) }
                LobbyRailItem(Icons.Filled.Settings, "Настройка") { vm.go(DuoScreen.Settings) }
                LobbyRailItem(Icons.Filled.ExitToApp, "Выход") { vm.exitApp(ctx) }
            }
            Spacer(Modifier.width(10.dp))

            // ===== ЛЕВАЯ ПАНЕЛЬ: ПРОФИЛЬ + ДРУЗЬЯ =====
            Column(modifier = Modifier.width(200.dp).fillMaxHeight()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .border(1.5.dp, Color(0x66FFFFFF), RoundedCornerShape(999.dp))
                    ) { AvatarView(myPhoto, 44) }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(nick, color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            profile?.username?.takeIf { it.isNotEmpty() }?.let { "@$it" } ?: "в лобби",
                            color = Color(0xFFCDD4F2), fontSize = 11.sp, maxLines = 1
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.82f)
                        .duoGlass(RoundedCornerShape(16.dp), DuoGlassStyle)
                        .border(1.dp, panelBorder, RoundedCornerShape(16.dp))
                        .padding(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Person, null, tint = Color(0xFFDDE3FF), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Мои друзья", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Spacer(Modifier.weight(1f))
                        Text("+${friends.size}", color = hubViolet, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (friends.isEmpty()) {
                            item { Text("Друзей пока нет", color = Color(0xFFCDD4F2), fontSize = 11.sp) }
                        }
                        items(friends) { f ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                AvatarView(f.photo, 28)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(f.nick.ifEmpty { "Игрок" }, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Недавно", color = Color(0xFFB9C0E0), fontSize = 9.sp, maxLines = 1)
                                }
                                Box(
                                    modifier = Modifier
                                        .duoGlass(RoundedCornerShape(9.dp), DuoGlassChipStyle)
                                        .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(9.dp))
                                        .clickable { invite(f) }
                                        .padding(horizontal = 7.dp, vertical = 4.dp)
                                ) {
                                    Text("Пригл.", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .duoGlass(RoundedCornerShape(11.dp), DuoGlassChipStyle)
                            .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(11.dp))
                            .clickable { vm.go(DuoScreen.Friends) }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("+ Найти друзей", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.width(10.dp))

            // ===== ЦЕНТР: подписи игроков и чат внизу =====
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                // Подписи под питомцами
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 46.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.Bottom) {
                        PlayerCard(hostNick, myPhoto, isHost = true)
                        if (guestPresent) PlayerCard(guestNick ?: "Гость", "", isHost = false)
                    }
                }

                // Приглашения (если гостя пригласили в лобби)
                if (invites.isNotEmpty()) {
                    Column(
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        invites.take(2).forEach { inv ->
                            Row(
                                modifier = Modifier
                                    .duoGlass(RoundedCornerShape(12.dp), DuoGlassChipStyle)
                                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("${inv.fromNick} приглашает в лобби", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                AccentButton("Войти") { join(inv) }
                            }
                        }
                    }
                }

                // Чат комнаты внизу по центру
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth(0.86f)
                        .duoGlass(RoundedCornerShape(12.dp), DuoGlassChipStyle)
                        .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val last = shared?.chat?.lastOrNull()
                    if (last != null) {
                        Text("${last.nick}: ${last.text}", color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    } else {
                        Text("Комната создана. Пригласите друга из списка слева.", color = Color(0xFFCDD4F2), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    }
                    BasicTextField(
                        value = roomChat,
                        onValueChange = { roomChat = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 12.sp),
                        cursorBrush = SolidColor(Color(0xFF9FB6FF)),
                        modifier = Modifier.width(150.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = {
                            vm.controller.sendRoomChat(roomChat); roomChat = ""
                        }),
                        decorationBox = { inner ->
                            Box(
                                modifier = Modifier
                                    .duoGlass(RoundedCornerShape(9.dp), DuoGlassChipStyle)
                                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(9.dp))
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                if (roomChat.isEmpty()) Text("Сообщение...", color = Color(0xFFB9C0E0), fontSize = 11.sp)
                                inner()
                            }
                        }
                    )
                    Box(
                        modifier = Modifier
                            .duoGlass(RoundedCornerShape(9.dp), DuoGlassChipStyle)
                            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(9.dp))
                            .clickable { vm.controller.sendRoomChat(roomChat); roomChat = "" }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text("➤", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.width(10.dp))

            // ===== ПРАВО: СМЕНИТЬ РЕЖИМ + ЗЕЛЁНАЯ ИГРАТЬ =====
            Column(
                modifier = Modifier.width(200.dp).fillMaxHeight(),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Bottom
            ) {
                ErrorText(err.ifEmpty { wsError })
                if (shared != null || myRole == 1) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .duoGlass(RoundedCornerShape(12.dp), DuoGlassChipStyle)
                            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(12.dp))
                            .clickable {
                                vm.controller.endSession()
                                vm.rootTo(DuoScreen.Home)
                            }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("ВЫЙТИ ИЗ ЛОББИ", color = Color(0xFFFFB4B4), fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.5.sp)
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .duoGlass(RoundedCornerShape(14.dp), DuoGlassStyle)
                        .border(1.dp, panelBorder, RoundedCornerShape(14.dp))
                        .clickable {
                            vm.modeSelectReturn.value = DuoScreen.Menu
                            vm.go(DuoScreen.SelectMode)
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text("СМЕНИТЬ РЕЖИМ", color = Color.White, fontWeight = FontWeight.Black, fontSize = 12.sp, letterSpacing = 0.5.sp)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        chosenMode?.let { modeTitle(it) } ?: "ВЫБЕРИТЕ РЕЖИМ",
                        color = if (chosenMode != null) Color(0xFF9CF0A0) else Color(0xFFB9C0E0),
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.verticalGradient(listOf(lobbyGreenTop, lobbyGreenBottom)))
                        .border(1.5.dp, Color(0x88C8FFD8), RoundedCornerShape(14.dp))
                        .clickable { play() },
                    contentAlignment = Alignment.Center
                ) {
                    Text("ИГРАТЬ", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                }
            }
        }
    }
}

@Composable
private fun LobbyRailItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .duoGlass(RoundedCornerShape(13.dp), DuoGlassChipStyle)
            .background(if (selected) Color(0x443B5BD6) else Color.Transparent)
            .border(if (selected) 1.dp else 0.dp, if (selected) Color(0x669AA8FF) else Color.Transparent, RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) Color(0xFFDDE3FF) else Color(0xFFB9BFD9),
            modifier = Modifier.size(20.dp)
        )
        Text(
            label,
            color = if (selected) Color(0xFFE8ECFF) else Color(0xFFB9BFD9),
            fontSize = 8.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1
        )
    }
}

/** Карточка игрока под его питомцем: ник и маленький аватар. */
@Composable
private fun PlayerCard(nick: String, photo: String, isHost: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .width(64.dp)
                .height(48.dp)
                .duoGlass(RoundedCornerShape(10.dp), DuoGlassStyle)
                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (isHost) {
                AvatarView(photo, 34)
            } else {
                Text(nick.take(1).uppercase(), color = Color(0xFFDDE3FF), fontSize = 18.sp, fontWeight = FontWeight.Black)
            }
        }
        Spacer(Modifier.height(3.dp))
        Text(nick, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun modeTitle(mode: Mode): String = when (mode) {
    Mode.Riddle -> "Загадки"
    Mode.Checkers -> "Шашки"
    Mode.Words -> "Слова"
    Mode.TruthOrDare -> "Правда или действие"
    Mode.Watch -> "Смотреть вместе"
}
