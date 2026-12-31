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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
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
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import ru.tima.duelzagadok.core.Mode
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.collectLatest
import ru.tima.duelzagadok.core.FriendItem
import ru.tima.duelzagadok.ui.DuoScreen
import ru.tima.duelzagadok.ui.DuoGlassChipStyle
import ru.tima.duelzagadok.ui.DuoGlassPanelStyle
import ru.tima.duelzagadok.ui.DuoGlassStyle
import ru.tima.duelzagadok.ui.duoGlass
import ru.tima.duelzagadok.ui.DuoViewModel

private val panelColor = Color(0x80131026)
private val panelBorder = Color(0x33FFFFFF)
private val hubViolet = Color(0xFF9FB6FF)
private val playOrangeTop = Color(0xFFFFB04A)
private val playOrangeBottom = Color(0xFFFF6A1E)

/**
 * Главное меню (хаб): левый рейл разделов, профиль, панель друзей,
 * танцующий питомец и кнопка «ИГРАТЬ» (ведёт к выбору режима).
 */
@Composable
fun HomeHubScreen(vm: DuoViewModel) {
    val user by vm.account.user.collectAsState()
    val profile by vm.account.profile.collectAsState()
    var friends by remember { mutableStateOf<List<FriendItem>>(emptyList()) }
    var petIndex by remember { mutableStateOf(0) }
    val chosenMode by vm.controller.chosenMode.collectAsState()
    var lastTapAt by remember { mutableStateOf(0L) }
    // 3D-модели питомцев: пока есть только панда. Остальные (Кот/Лис/Робот)
    // подключатся, когда пользователь пришлёт их GLB-модели.
    val availablePets = remember { listOf(PetKind.Panda) }
    var angryTick by remember { mutableStateOf(0) }
    var showAngry by remember { mutableStateOf(false) }
    LaunchedEffect(angryTick) {
        if (angryTick > 0) {
            showAngry = true
            kotlinx.coroutines.delay(1400)
            showAngry = false
        }
    }

    LaunchedEffect(user?.uid) {
        if (user == null) { friends = emptyList(); return@LaunchedEffect }
        vm.friends.friendsFlow().collectLatest { friends = it }
    }

    val nick = profile?.nick?.ifEmpty { null } ?: user?.displayName ?: vm.store.lastNick().ifEmpty { "Гость" }
    val sub = profile?.username?.takeIf { it.isNotEmpty() }?.let { "@$it" }
        ?: user?.email?.substringBefore("@") ?: "войдите в аккаунт"

    Box(modifier = Modifier.fillMaxSize()) {
        // Панда — по центру всего экрана, за панелями.
        // 1 тап — реакция и смена анимации; 2 тапа за 1.5 с — смена питомца.
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val kind = availablePets[petIndex % availablePets.size]
            HubPet(
                kind = kind,
                angry = showAngry,
                modifier = Modifier
                    .size(300.dp)
                    .pointerInput(Unit) {
                        detectTapGestures {
                            val now = System.currentTimeMillis()
                            if (now - lastTapAt <= 1500L) {
                                if (availablePets.size > 1) petIndex++
                                lastTapAt = 0L
                            } else {
                                lastTapAt = now
                                angryTick++
                                pandaPetTap()
                            }
                        }
                    }
            )
        }

        Row(modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp)) {
            // ===== ЛЕВЫЙ РЕЙЛ =====
            Column(
                modifier = Modifier
                    .width(88.dp)
                    .fillMaxHeight()
                    .duoGlass(RoundedCornerShape(20.dp), DuoGlassPanelStyle)
                    .border(1.dp, panelBorder, RoundedCornerShape(20.dp))
                    .padding(vertical = 8.dp, horizontal = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                RailItem(Icons.Filled.PlayArrow, "Играть", selected = true) {
                    vm.screen.value = DuoScreen.Home
                }
                RailItem(Icons.Filled.Person, "Профиль") { vm.screen.value = DuoScreen.Profile }
                RailItem(Icons.Filled.People, "Друзья") { vm.screen.value = DuoScreen.Friends }
                RailItem(Icons.Filled.Email, "Запросы") { vm.screen.value = DuoScreen.Requests }
                RailItem(Icons.Filled.Groups, "Лобби") { vm.screen.value = DuoScreen.Menu }
                RailItem(Icons.Outlined.ChatBubbleOutline, "Чат") { vm.screen.value = DuoScreen.Chat }
                RailItem(Icons.Filled.Settings, "Настройка") { vm.screen.value = DuoScreen.Settings }
            }
            Spacer(Modifier.width(12.dp))

            // ===== ПРОФИЛЬ + УМЕНЬШЕННАЯ ПАНЕЛЬ ДРУЗЕЙ =====
            Column(modifier = Modifier.width(196.dp).fillMaxHeight()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .border(1.5.dp, Color(0x66FFFFFF), RoundedCornerShape(999.dp))
                    ) {
                        AvatarView(profile?.photo ?: user?.photoUrl?.toString().orEmpty(), 54)
                    }
                    Column {
                        Text(nick, color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(sub, color = Color(0xFFCDD4F2), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(0.58f)
                        .duoGlass(RoundedCornerShape(16.dp), DuoGlassStyle)
                        .border(1.dp, panelBorder, RoundedCornerShape(16.dp))
                        .padding(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("Друзья", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(Modifier.weight(1f))
                        Text("+${friends.size}", color = hubViolet, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(3.dp))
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
                                    Text(if (f.username.isNotEmpty()) "@${f.username}" else "в друзьях", color = Color(0xFFB9C0E0), fontSize = 9.sp, maxLines = 1)
                                }
                                Box(
                                    modifier = Modifier
                                        .duoGlass(RoundedCornerShape(9.dp), DuoGlassChipStyle)
                                        .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(9.dp))
                                        .clickable { vm.screen.value = DuoScreen.Friends }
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
                            .clickable { vm.screen.value = DuoScreen.Friends }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("+ Найти друзей", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(Modifier.width(12.dp))
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                // ===== ПЛАШКА РЕЖИМА + КНОПКА ИГРАТЬ СПРАВА ВНИЗУ =====
                Column(
                    modifier = Modifier.align(Alignment.BottomEnd),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(230.dp)
                            .height(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xB3101226))
                            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(12.dp))
                            .clickable { vm.screen.value = DuoScreen.SelectMode },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            chosenMode?.let { modeTitle(it).uppercase() } ?: "ВЫБЕРИТЕ РЕЖИМ",
                            color = if (chosenMode != null) Color(0xFF9CF0A0) else Color(0xFFB9C0E0),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(230.dp)
                            .height(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.verticalGradient(listOf(playOrangeTop, playOrangeBottom)))
                            .border(1.5.dp, Color(0x88FFD9A8), RoundedCornerShape(14.dp))
                            .clickable {
                                val mode = chosenMode
                                if (mode == null) {
                                    vm.screen.value = DuoScreen.SelectMode
                                } else {
                                    // Второй тап: создаём комнату и запускаем матч в выбранном режиме.
                                    val n = vm.controller.myNick.value.ifEmpty { nick }.ifEmpty { "Игрок 1" }
                                    if (vm.controller.shared.value == null) {
                                        vm.controller.createRoom(n, mode, "easy", 20, launchRiddle = false)
                                    }
                                    vm.controller.selectMode(mode)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "ИГРАТЬ",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }
        }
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
            .duoGlass(RoundedCornerShape(14.dp), DuoGlassChipStyle)
            .background(if (selected) Color(0x443B5BD6) else Color.Transparent)
            .border(if (selected) 1.dp else 0.dp, if (selected) Color(0x669AA8FF) else Color.Transparent, RoundedCornerShape(14.dp))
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

private fun modeTitle(mode: Mode): String = when (mode) {
    Mode.Riddle -> "Загадки"
    Mode.Checkers -> "Шашки"
    Mode.Words -> "Слова"
    Mode.TruthOrDare -> "Правда или действие"
    Mode.Watch -> "Смотреть вместе"
}
