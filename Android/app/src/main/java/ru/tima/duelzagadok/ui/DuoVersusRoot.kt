package ru.tima.duelzagadok.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import ru.tima.duelzagadok.audio.MenuMusic
import ru.tima.duelzagadok.core.FriendItem
import ru.tima.duelzagadok.ui.screens.AuthScreen
import ru.tima.duelzagadok.ui.screens.ChatScreen
import ru.tima.duelzagadok.ui.screens.CheckersScreen
import ru.tima.duelzagadok.ui.screens.FriendsScreen
import ru.tima.duelzagadok.ui.screens.MenuScreen
import ru.tima.duelzagadok.ui.screens.ProfileScreen
import ru.tima.duelzagadok.ui.screens.RequestsScreen
import ru.tima.duelzagadok.ui.screens.RiddleScreen
import ru.tima.duelzagadok.ui.screens.SettingsScreen
import ru.tima.duelzagadok.ui.screens.TodScreen
import ru.tima.duelzagadok.ui.screens.WatchScreen
import ru.tima.duelzagadok.ui.screens.WordsScreen
import ru.tima.duelzagadok.ui.theme.DuoColors
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class DuoScreen {
    Home, Menu, Game, Words, Checkers, TruthOrDare, Watch,
    Profile, Auth, Settings, Friends, Requests, Chat
}

@Composable
fun DuoVersusRoot() {
    val vm: DuoViewModel = viewModel()
    val screen by vm.screen
    val context = LocalContext.current
    val music = remember { MenuMusic(context) }
    var chatFriend by remember { mutableStateOf<FriendItem?>(null) }
    var showSplash by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(1400)
        showSplash = false
    }
    LaunchedEffect(screen) {
        if (screen == DuoScreen.Menu || screen == DuoScreen.Home) music.play() else music.pause()
    }
    DisposableEffect(Unit) {
        onDispose { music.release() }
    }

    Box(modifier = Modifier.fillMaxSize().background(DuoColors.Bg)) {
        LiquidBackground()
        if (showSplash && screen == DuoScreen.Home) {
            HomeSplash()
        } else {
            Box(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(160)) },
                    label = "screen"
                ) { target ->
                    when (target) {
                        DuoScreen.Home, DuoScreen.Menu -> MenuScreen(vm)
                        DuoScreen.Game -> RiddleScreen(vm)
                        DuoScreen.Words -> WordsScreen(vm)
                        DuoScreen.Checkers -> CheckersScreen(vm)
                        DuoScreen.TruthOrDare -> TodScreen(vm)
                        DuoScreen.Watch -> WatchScreen(vm)
                        DuoScreen.Profile -> ProfileScreen(
                            account = vm.account,
                            onBack = { vm.screen.value = DuoScreen.Menu },
                            onOpenSettings = { vm.screen.value = DuoScreen.Settings },
                            onOpenAuth = { vm.screen.value = DuoScreen.Auth }
                        )
                        DuoScreen.Auth -> AuthScreen(
                            account = vm.account,
                            onBack = { vm.screen.value = DuoScreen.Menu },
                            onSuccess = { vm.screen.value = DuoScreen.Menu }
                        )
                        DuoScreen.Settings -> SettingsScreen(
                            account = vm.account,
                            onBack = { vm.screen.value = DuoScreen.Menu }
                        )
                        DuoScreen.Friends -> FriendsScreen(
                            account = vm.account,
                            friends = vm.friends,
                            onBack = { vm.screen.value = DuoScreen.Menu },
                            onOpenChat = { chatFriend = it; vm.screen.value = DuoScreen.Chat },
                            currentRoomKey = vm.controller.shared.value?.key ?: "",
                            onInvited = {}
                        )
                        DuoScreen.Requests -> RequestsScreen(
                            account = vm.account,
                            friends = vm.friends,
                            onBack = { vm.screen.value = DuoScreen.Menu }
                        )
                        DuoScreen.Chat -> ChatScreen(
                            account = vm.account,
                            friends = vm.friends,
                            friend = chatFriend,
                            onBack = { vm.screen.value = DuoScreen.Menu },
                            onPickFriend = { chatFriend = it }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeSplash() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "DuoVersus",
                fontSize = 46.sp,
                fontWeight = FontWeight.Black,
                color = DuoColors.Text
            )
            Spacer(Modifier.height(10.dp))
            Text("Дуэль и режимы на двоих", fontSize = 16.sp, color = DuoColors.Muted)
        }
    }
}
