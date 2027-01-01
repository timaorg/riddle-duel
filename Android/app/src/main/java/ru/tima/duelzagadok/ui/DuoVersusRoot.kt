package ru.tima.duelzagadok.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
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
import ru.tima.duelzagadok.ui.screens.WardrobeScreen
import ru.tima.duelzagadok.ui.screens.WatchScreen
import ru.tima.duelzagadok.ui.screens.WordsScreen
import ru.tima.duelzagadok.ui.theme.DuoColors
import dev.chrisbanes.haze.hazeSource
import androidx.compose.foundation.background

enum class DuoScreen {
    Home, Menu, Game, Words, Checkers, TruthOrDare, Watch,
    SelectMode, Profile, Auth, Settings, Friends, Requests, Chat, Wardrobe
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

    // Системная «Назад» — ровно один шаг по истории экранов.
    // В самом корне (главная без истории) — полный выход: сессия, музыка, процесс.
    BackHandler(enabled = !showSplash) {
        if (!vm.back()) vm.exitApp(context)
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
                vm.go(DuoScreen.Home)
            })
        } else {
            CompositionLocalProvider(LocalDuoHazeState provides hazeState) {
                HubBackground(modifier = Modifier.hazeSource(hazeState))
                Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                AdaptiveScreenBox {
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(160)) },
                    label = "screen"
                ) { target ->
                    when (target) {
                        DuoScreen.Home -> HomeHubScreen(vm)
                        DuoScreen.Wardrobe -> WardrobeScreen(vm)
                        DuoScreen.SelectMode -> SelectModeScreen(vm)
                        DuoScreen.Menu -> HubScreen(vm)
                        DuoScreen.Game -> RiddleScreen(vm)
                        DuoScreen.Words -> WordsScreen(vm)
                        DuoScreen.Checkers -> CheckersScreen(vm)
                        DuoScreen.TruthOrDare -> TodScreen(vm)
                        DuoScreen.Watch -> WatchScreen(vm)
                        DuoScreen.Profile -> ProfileScreen(
                            account = vm.account,
                            onBack = { if (!vm.back()) vm.rootTo(DuoScreen.Home) },
                            onOpenSettings = { vm.go(DuoScreen.Settings) },
                            onOpenAuth = { vm.go(DuoScreen.Auth) }
                        )
                        DuoScreen.Auth -> AuthScreen(
                            account = vm.account,
                            onBack = { if (!vm.back()) vm.rootTo(DuoScreen.Home) },
                            onSuccess = { vm.go(DuoScreen.Home) }
                        )
                        DuoScreen.Settings -> SettingsScreen(
                            account = vm.account,
                            onBack = { if (!vm.back()) vm.rootTo(DuoScreen.Home) },
                            onOpenAuth = { vm.go(DuoScreen.Auth) }
                        )
                        DuoScreen.Friends -> FriendsScreen(
                            account = vm.account,
                            friends = vm.friends,
                            onBack = { if (!vm.back()) vm.rootTo(DuoScreen.Home) },
                            onOpenChat = { chatFriend = it; vm.go(DuoScreen.Chat) },
                            currentRoomKey = vm.controller.shared.value?.key ?: "",
                            onInvited = {}
                        )
                        DuoScreen.Requests -> RequestsScreen(
                            account = vm.account,
                            friends = vm.friends,
                            onBack = { if (!vm.back()) vm.rootTo(DuoScreen.Home) }
                        )
                        DuoScreen.Chat -> ChatScreen(
                            account = vm.account,
                            friends = vm.friends,
                            friend = chatFriend,
                            onBack = { if (!vm.back()) vm.rootTo(DuoScreen.Home) },
                            onPickFriend = { chatFriend = it },
                            onNavigate = { vm.go(it) }
                        )
                    }
                }
                }
                }
            }
        }
    }
}

/**
 * Адаптивный масштаб интерфейса под фактическую область экрана.
 * Вёрстка рассчитана на «эталонный» экран OnePlus 15 (~800x430 dp с учётом
 * выреза и системных панелей): на таких и больших экранах масштаб 1:1,
 * на меньших — пропорционально уменьшаем плотность, чтобы всё содержимое
 * помещалось целиком. Системный масштаб шрифта не разрывает раскладку:
 * sp масштабируются вместе с интерфейсом (fontScale = 1).
 */
private const val DESIGN_WIDTH_DP = 800f
private const val DESIGN_HEIGHT_DP = 430f

@Composable
private fun AdaptiveScreenBox(content: @Composable () -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val base = LocalDensity.current
        val wPx = with(base) { maxWidth.toPx() }
        val hPx = with(base) { maxHeight.toPx() }
        val scale = minOf(
            maxWidth.value / DESIGN_WIDTH_DP,
            maxHeight.value / DESIGN_HEIGHT_DP
        ).coerceIn(0.55f, 1.0f)
        val scaled = Density(base.density * scale, fontScale = 1f)
        CompositionLocalProvider(LocalDensity provides scaled) {
            val w = with(scaled) { wPx.toDp() }
            val h = with(scaled) { hPx.toDp() }
            Box(modifier = Modifier.requiredSize(w, h)) {
                content()
            }
        }
    }
}
