package ru.tima.duelzagadok.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.tima.duelzagadok.ui.DuoGlassChipStyle
import ru.tima.duelzagadok.ui.DuoGlassPanelStyle
import ru.tima.duelzagadok.ui.DuoGlassStyle
import ru.tima.duelzagadok.ui.DuoScreen
import ru.tima.duelzagadok.ui.DuoViewModel
import ru.tima.duelzagadok.ui.SectionTitle
import ru.tima.duelzagadok.ui.duoGlass

private val wardrobeBorder = Color(0x33FFFFFF)
private val wardrobeAccent = Color(0xFF9FB6FF)

/**
 * Гардероб питомца: выбор питомца, его анимации и наряда.
 * Справа — живой 3D-предпросмотр, слева — разделы с кнопками.
 */
@Composable
fun WardrobeScreen(vm: DuoViewModel) {
    val chosenPet by vm.controller.chosenPet.collectAsState()
    val chosenAnim by vm.controller.chosenPetAnim.collectAsState()
    val chosenOutfit by vm.controller.chosenPetOutfit.collectAsState()
    val care by vm.controller.petCare.collectAsState()
    var lastTapAt by remember { mutableStateOf(0L) }
    val pet = remember(chosenPet) { PetKind.byId(chosenPet) }

    Box(modifier = Modifier.fillMaxSize()) {
        // Живой 3D-предпросмотр за панелью.
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            HubPet(
                kind = pet,
                anim = chosenAnim,
                outfit = chosenOutfit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(pet) {
                        detectTapGestures {
                            val now = System.currentTimeMillis()
                            if (now - lastTapAt <= 1500L) {
                                lastTapAt = 0L
                                val next = PetKind.entries[(pet.ordinal + 1) % PetKind.entries.size]
                                vm.controller.choosePet(next.id)
                            } else {
                                lastTapAt = now
                                petTap(0)
                            }
                        }
                    }
            )
        }

        Row(modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp)) {
            // ===== ЛЕВЫЙ РЕЙЛ =====
            Column(
                modifier = Modifier
                    .width(76.dp)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .duoGlass(RoundedCornerShape(20.dp), DuoGlassPanelStyle)
                    .border(1.dp, wardrobeBorder, RoundedCornerShape(20.dp))
                    .padding(vertical = 6.dp, horizontal = 5.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                RailItem(Icons.Filled.PlayArrow, "Играть") { vm.go(DuoScreen.Home) }
                RailItem(Icons.Filled.Person, "Профиль") { vm.go(DuoScreen.Profile) }
                RailItem(Icons.Filled.People, "Друзья") { vm.go(DuoScreen.Friends) }
                RailItem(Icons.Filled.Email, "Запросы") { vm.go(DuoScreen.Requests) }
                RailItem(Icons.Filled.Groups, "Лобби") { vm.go(DuoScreen.Menu) }
                RailItem(Icons.Filled.Checkroom, "Гардероб", selected = true) { vm.go(DuoScreen.Wardrobe) }
                RailItem(Icons.Outlined.ChatBubbleOutline, "Чат") { vm.go(DuoScreen.Chat) }
                RailItem(Icons.Filled.Settings, "Настройка") { vm.go(DuoScreen.Settings) }
            }
            Spacer(Modifier.width(10.dp))

            // ===== ПАНЕЛЬ ГАРДЕРОБА =====
            Column(
                modifier = Modifier
                    .width(250.dp)
                    .fillMaxHeight()
                    .duoGlass(RoundedCornerShape(18.dp), DuoGlassStyle)
                    .border(1.dp, wardrobeBorder, RoundedCornerShape(18.dp))
                    .padding(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text("Гардероб", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Spacer(Modifier.weight(1f))
                    Text(pet.title, color = wardrobeAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Spacer(Modifier.height(8.dp))
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    SectionTitle("Питомец")
                    Spacer(Modifier.height(4.dp))
                    WrapChips(
                        items = PetKind.entries.sortedBy { if (it.living) 0 else 1 }.map { it.id to it.title },
                        selected = chosenPet.ifEmpty { "cat" }
                    ) { id -> vm.controller.choosePet(id) }
                    Spacer(Modifier.height(10.dp))
                    SectionTitle("Действия")
                    Spacer(Modifier.height(4.dp))
                    WrapChips(
                        items = petActionsFor(pet),
                        selected = chosenAnim.ifEmpty { "idle" }
                    ) { anim ->
                        vm.controller.choosePetAnim(anim)
                        petSetAnim(0, anim)
                    }
                    if (pet.living) {
                        Spacer(Modifier.height(10.dp))
                        SectionTitle("Эмоции")
                        Spacer(Modifier.height(4.dp))
                        WrapChips(
                            items = PET_EMOTIONS,
                            selected = chosenAnim
                        ) { emotion ->
                            vm.controller.choosePetAnim(emotion)
                            petSetAnim(0, emotion)
                        }
                    }
                    if (pet.vuena) {
                        Spacer(Modifier.height(10.dp))
                        SectionTitle("Наряд")
                        Spacer(Modifier.height(4.dp))
                        WrapChips(
                            items = PET_OUTFITS,
                            selected = chosenOutfit
                        ) { outfit ->
                            vm.controller.choosePetOutfit(outfit)
                            petSetOutfit(0, outfit)
                        }
                    }
                    if (pet.living) {
                        Spacer(Modifier.height(12.dp))
                        SectionTitle("Уход")
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${care.hint()}   •   Настроение ${care.mood}   Сытость ${care.satiety}   Энергия ${care.energy}",
                            color = Color(0xFFCDD4F2), fontSize = 10.sp
                        )
                        Spacer(Modifier.height(6.dp))
                        WrapChips(
                            items = listOf(
                                "feed" to "Покормить",
                                "pet" to "Погладить",
                                "play" to "Поиграть",
                                "sleep" to "Спать"
                            ),
                            selected = ""
                        ) { action ->
                            when (action) {
                                "feed" -> vm.controller.petFeed()
                                "pet" -> vm.controller.petPet()
                                "play" -> vm.controller.petPlay()
                                "sleep" -> vm.controller.petSleep()
                            }
                            val clip = when (action) {
                                "feed" -> "eat"
                                "play" -> "happy"
                                "sleep" -> "sleep"
                                else -> "happy"
                            }
                            petTrigger(0, clip)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (pet.living) "Один тап по питомцу — реакция. Двойной тап — следующий питомец."
                        else "Нажмите на питомца — реакция. Двойной тап по сцене — следующий питомец.",
                        color = Color(0xFFB9C0E0), fontSize = 10.sp
                    )
                }
            }
            Spacer(Modifier.weight(1f))
        }
    }
}

/** Ряд чипов с переносом по строкам. */
@Composable
private fun WrapChips(
    items: List<Pair<String, String>>,
    selected: String,
    onPick: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { (id, label) ->
                    val active = id == selected
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .duoGlass(RoundedCornerShape(10.dp), if (active) DuoGlassChipStyle else DuoGlassStyle)
                            .background(if (active) Color(0x443B5BD6) else Color.Transparent)
                            .border(
                                1.dp,
                                if (active) Color(0x669AA8FF) else Color(0x22FFFFFF),
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onPick(id) }
                            .padding(horizontal = 6.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            color = if (active) Color(0xFFE8ECFF) else Color(0xFFB9BFD9),
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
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
