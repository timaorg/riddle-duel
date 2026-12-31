package ru.tima.duelzagadok.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.tima.duelzagadok.audio.MenuMusic
import ru.tima.duelzagadok.core.FriendItem
import ru.tima.duelzagadok.ui.screens.AuthScreen
import ru.tima.duelzagadok.ui.screens.ChatScreen
import ru.tima.duelzagadok.ui.screens.CheckersScreen
import ru.tima.duelzagadok.ui.screens.FriendsScreen
import ru.tima.duelzagadok.ui.screens.HomeHubScreen
import ru.tima.duelzagadok.ui.screens.HubScreen
import ru.tima.duelzagadok.ui.screens.ProfileScreen
import ru.tima.duelzagadok.ui.screens.RequestsScreen
import ru.tima.duelzagadok.ui.screens.RiddleScreen
import ru.tima.duelzagadok.ui.screens.SelectModeScreen
import ru.tima.duelzagadok.ui.screens.SettingsScreen
import ru.tima.duelzagadok.ui.screens.TodScreen
import ru.tima.duelzagadok.ui.screens.WatchScreen
import ru.tima.duelzagadok.ui.screens.WordsScreen
import ru.tima.duelzagadok.ui.theme.DuoColors
import dev.chrisbanes.haze.hazeSource
import androidx.compose.foundation.background

enum class DuoScreen {
    Home, Menu, Game, Words, Checkers, TruthOrDare, Watch,
    SelectMode, Profile, Auth, Settings, Friends, Requests, Chat
}

@Composable
fun DuoVersusRoot() {
    val vm: DuoViewModel = viewModel()
    val screen by vm.screen
    val context = LocalContext.current
    val music = remember { MenuMusic(context) }
    var chatFriend by remember { mutableStateOf<FriendItem?>(null) }
    var showSplash by remember { mutableStateOf(true) }
    val hazeState = rememberDuoHazeState()

    BackHandler(enabled = !showSplash && screen != DuoScreen.Home) {
        if (screen == DuoScreen.SelectMode) {
            vm.screen.value = vm.modeSelectReturn.value
        } else if (screen == DuoScreen.Menu) {
            vm.screen.value = DuoScreen.Home
        } else {
            val isMode = screen == DuoScreen.Game || screen == DuoScreen.Words ||
                screen == DuoScreen.Checkers || screen == DuoScreen.TruthOrDare || screen == DuoScreen.Watch
            if (isMode) vm.controller.leaveToMenu()
            vm.screen.value = DuoScreen.Home
        }
    }
    LaunchedEffect(showSplash, screen) {
        if (!showSplash && (screen == DuoScreen.Menu || screen == DuoScreen.Home)) music.play() else music.pause()
    }
    DisposableEffect(Unit) {
        onDispose { music.release() }
    }

    Box(modifier = Modifier.fillMaxSize().background(DuoColors.Bg)) {
        if (showSplash) {
            VexelSplash(onDone = {
                showSplash = false
                vm.screen.value = DuoScreen.Home
            })
        } else {
            CompositionLocalProvider(LocalDuoHazeState provides hazeState) {
                HubBackground(modifier = Modifier.hazeSource(hazeState))
                Box(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(160)) },
                    label = "screen"
                ) { target ->
                    when (target) {
                        DuoScreen.Home -> HomeHubScreen(vm)
                        DuoScreen.SelectMode -> SelectModeScreen(vm)
                        DuoScreen.Menu -> HubScreen(vm)
                        DuoScreen.Game -> RiddleScreen(vm)
                        DuoScreen.Words -> WordsScreen(vm)
                        DuoScreen.Checkers -> CheckersScreen(vm)
                        DuoScreen.TruthOrDare -> TodScreen(vm)
                        DuoScreen.Watch -> WatchScreen(vm)
                        DuoScreen.Profile -> ProfileScreen(
                            account = vm.account,
                            onBack = { vm.screen.value = DuoScreen.Home },
                            onOpenSettings = { vm.screen.value = DuoScreen.Settings },
                            onOpenAuth = { vm.screen.value = DuoScreen.Auth }
                        )
                        DuoScreen.Auth -> AuthScreen(
                            account = vm.account,
                            onBack = { vm.screen.value = DuoScreen.Home },
                            onSuccess = { vm.screen.value = DuoScreen.Home }
                        )
                        DuoScreen.Settings -> SettingsScreen(
                            account = vm.account,
                            onBack = { vm.screen.value = DuoScreen.Home },
                            onOpenAuth = { vm.screen.value = DuoScreen.Auth }
                        )
                        DuoScreen.Friends -> FriendsScreen(
                            account = vm.account,
                            friends = vm.friends,
                            onBack = { vm.screen.value = DuoScreen.Home },
                            onOpenChat = { chatFriend = it; vm.screen.value = DuoScreen.Chat },
                            currentRoomKey = vm.controller.shared.value?.key ?: "",
                            onInvited = {}
                        )
                        DuoScreen.Requests -> RequestsScreen(
                            account = vm.account,
                            friends = vm.friends,
                            onBack = { vm.screen.value = DuoScreen.Home }
                        )
                        DuoScreen.Chat -> ChatScreen(
                            account = vm.account,
                            friends = vm.friends,
                            friend = chatFriend,
                            onBack = { vm.screen.value = DuoScreen.Home },
                            onPickFriend = { chatFriend = it },
                            onNavigate = { vm.screen.value = it }
                        )
                    }
                }
                }
            }
        }
    }
}
