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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import ru.tima.duelzagadok.core.FriendItem
import ru.tima.duelzagadok.core.InviteItem
import ru.tima.duelzagadok.ui.AccentButton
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
    var invites by remember { mutableStateOf<List<InviteItem>>(emptyList()) }
    val scope = rememberCoroutineScope()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val chosenMode by vm.controller.chosenMode.collectAsState()
    val chosenPet by vm.controller.chosenPet.collectAsState()
    val petAnim by vm.controller.chosenPetAnim.collectAsState()
    val petOutfit by vm.controller.chosenPetOutfit.collectAsState()
    val care by vm.controller.petCare.collectAsState()
    var lastTapAt by remember { mutableStateOf(0L) }
    var petX by remember { mutableStateOf(0f) }
    val pet = remember(chosenPet) { PetKind.byId(chosenPet) }
    // Живой питомец сам себя занимает: гуляет, садится или спит по состоянию.
    // Анимация задаётся снаружи, а движение — мягким смещением по X.
    var lifeAnim by remember { mutableStateOf("") }

    LaunchedEffect(user?.uid) {
        if (user == null) { friends = emptyList(); invites = emptyList(); return@LaunchedEffect }
        vm.friends.friendsFlow().collectLatest { friends = it }
    }

    // Самостоятельная жизнь питомца (работает для всех живых моделей).
    // Работает, пока игрок не выбрал конкретное действие в гардеробе (anim != idle).
    LaunchedEffect(pet.living, pet.id, petAnim) {
        if (!pet.living) { lifeAnim = ""; return@LaunchedEffect }
        if (petAnim.isNotEmpty() && petAnim != "idle") {
            // Игрок сам выбрал действие — не мешаем.
            lifeAnim = petAnim
            return@LaunchedEffect
        }
        while (true) {
            val care = vm.controller.petCare.value
            val moodAnim = care.emotion()
            if (moodAnim == "sleepy") {
                petSetAnim(0, "sleep"); lifeAnim = "sleep"
                delay(12_000)
                petSetAnim(0, moodAnim); lifeAnim = moodAnim
                delay(4_000)
                continue
            }
            // Показать настроение (happy/sad/hungry/angry/curious/idle).
            petSetAnim(0, moodAnim); lifeAnim = moodAnim
            delay(6_000)
            if (care.energy < 35) {
                // Устал — отдыхает (у Vuena есть «сидеть», у Gobkit — покой).
                val rest = if (pet.vuena) "sit" else "idle"
                petSetAnim(0, rest); lifeAnim = rest
                delay(7_000)
                continue
            }
            // Погулять: идём плавно, небольшими шагами (модель «шагает» в такт).
            val dir = if (kotlin.random.Random.nextBoolean()) 1f else -1f
            petSetAnim(0, "walk"); lifeAnim = "walk"
            val from = petX
            val target = (petX + dir * 0.30f).coerceIn(-0.34f, 0.34f)
            val steps = 12
            for (i in 1..steps) {
                petX = from + (target - from) * i / steps
                delay(85)
            }
            delay(350)
            // Отдохнуть.
            val rest = if (pet.vuena) "sit" else "idle"
            petSetAnim(0, rest); lifeAnim = rest
            delay(5_000)
            val mood2 = vm.controller.petCare.value.emotion()
            petSetAnim(0, mood2); lifeAnim = mood2
            delay(4_000)
        }
    }
    LaunchedEffect(user?.uid) {
        if (user == null) return@LaunchedEffect
        vm.friends.invitesFlow().collectLatest { invites = it }
    }

    val nick = profile?.nick?.ifEmpty { null } ?: user?.displayName ?: vm.store.lastNick().ifEmpty { "Гость" }
    val sub = profile?.username?.takeIf { it.isNotEmpty() }?.let { "@$it" }
        ?: user?.email?.substringBefore("@") ?: "войдите в аккаунт"

    Box(modifier = Modifier.fillMaxSize()) {
        // Питомец — по центру всего экрана, за панелями.
        // 1 тап — реакция (шаг назад, злость) и смена танца;
        // 2 тапа за 1.5 с — переключение на следующего питомца.
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            HubPet(
                kind = pet,
                anim = if (pet.living && lifeAnim.isNotEmpty()) lifeAnim else petAnim,
                outfit = petOutfit,
                x = if (pet.living) petX else 0f,
                modifier = Modifier
                    .size(320.dp)
                    .pointerInput(pet) {
                        detectTapGestures {
                            val now = System.currentTimeMillis()
                            if (now - lastTapAt <= 1500L) {
                                lastTapAt = 0L
                                val next = PetKind.entries[(pet.ordinal + 1) % PetKind.entries.size]
                                vm.controller.choosePet(next.id)
                            } else {
                                lastTapAt = now
                                petTap()
                            }
                        }
                    }
            )
        }

        if (invites.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 10.dp)
                    .duoGlass(RoundedCornerShape(12.dp), DuoGlassChipStyle)
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val inv = invites.first()
                Text("${inv.fromNick} приглашает в лобби", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                AccentButton("Войти") {
                    vm.controller.acceptInvite(inv.roomKey, nick)
                    vm.go(DuoScreen.Menu)
                    scope.launch { runCatching { vm.friends.dismissInvite(inv.from) } }
                }
            }
        }

        Row(modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp)) {
            // ===== ЛЕВЫЙ РЕЙЛ =====
            Column(
                modifier = Modifier
                    .width(88.dp)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .duoGlass(RoundedCornerShape(20.dp), DuoGlassPanelStyle)
                    .border(1.dp, panelBorder, RoundedCornerShape(20.dp))
                    .padding(vertical = 5.dp, horizontal = 6.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                RailItem(Icons.Filled.PlayArrow, "Играть", selected = true) {
                    vm.go(DuoScreen.Home)
                }
                RailItem(Icons.Filled.Person, "Профиль") { vm.go(DuoScreen.Profile) }
                RailItem(Icons.Filled.People, "Друзья") { vm.go(DuoScreen.Friends) }
                RailItem(Icons.Filled.Email, "Запросы") { vm.go(DuoScreen.Requests) }
                RailItem(Icons.Filled.Groups, "Лобби") { vm.go(DuoScreen.Menu) }
                RailItem(Icons.Outlined.ChatBubbleOutline, "Чат") { vm.go(DuoScreen.Chat) }
                RailItem(Icons.Filled.Checkroom, "Гардероб") { vm.go(DuoScreen.Wardrobe) }
                RailItem(Icons.Filled.Settings, "Настройка") { vm.go(DuoScreen.Settings) }
                RailItem(Icons.Filled.ExitToApp, "Выход") { vm.exitApp(ctx) }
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
                                        .clickable {
                                            scope.launch {
                                                var key = vm.controller.shared.value?.key.orEmpty()
                                                if (key.isEmpty()) {
                                                    vm.controller.createRoom(nick, chosenMode ?: Mode.Riddle, "easy", 20, launchRiddle = false)
                                                    key = vm.controller.shared.value?.key.orEmpty()
                                                }
                                                val photo = profile?.photo ?: user?.photoUrl?.toString().orEmpty()
                                                runCatching { vm.friends.inviteFriend(f.uid, key, nick, photo) }
                                                    .onSuccess {
                                                        android.widget.Toast.makeText(
                                                            ctx, "Приглашение отправлено", android.widget.Toast.LENGTH_SHORT
                                                        ).show()
                                                        vm.go(DuoScreen.Menu)
                                                    }
                                                    .onFailure {
                                                        android.widget.Toast.makeText(
                                                            ctx, it.message ?: "Не удалось пригласить", android.widget.Toast.LENGTH_LONG
                                                        ).show()
                                                    }
                                            }
                                        }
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

            Spacer(Modifier.width(12.dp))
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                // ===== ПЛАШКА РЕЖИМА + КНОПКА ИГРАТЬ СПРАВА ВНИЗУ =====
                Column(
                    modifier = Modifier.align(Alignment.BottomEnd),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (pet.living) {
                        // Панель ухода — только у живых питомцев (Vuena).
                        Column(
                            modifier = Modifier
                                .width(230.dp)
                                .duoGlass(RoundedCornerShape(12.dp), DuoGlassChipStyle)
                                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Text(
                                "${care.hint()}  •  ${care.mood} / ${care.satiety} / ${care.energy}",
                                color = Color(0xFFDDE3FF), fontSize = 10.sp, fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Spacer(Modifier.height(5.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                CareChip("Корм") { vm.controller.petFeed(); petTrigger(0, "eat") }
                                CareChip("Гладить") { vm.controller.petPet(); petTrigger(0, "happy") }
                                CareChip("Спать") { vm.controller.petSleep(); petTrigger(0, "sleep") }
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .width(230.dp)
                            .height(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xB3101226))
                            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(12.dp))
                            .clickable {
                                vm.modeSelectReturn.value = DuoScreen.Home
                                vm.go(DuoScreen.SelectMode)
                            },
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
                                    vm.modeSelectReturn.value = DuoScreen.Home
                                    vm.go(DuoScreen.SelectMode)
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

private fun modeTitle(mode: Mode): String = when (mode) {
    Mode.Riddle -> "Загадки"
    Mode.Checkers -> "Шашки"
    Mode.Words -> "Слова"
    Mode.TruthOrDare -> "Правда или действие"
    Mode.Watch -> "Смотреть вместе"
}

@Composable
private fun CareChip(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(Color(0x33FFFFFF))
            .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
    }
}
