package ru.tima.duelzagadok.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import kotlinx.coroutines.delay
import ru.tima.duelzagadok.game.WatchLogic
import ru.tima.duelzagadok.ui.AccentButton
import ru.tima.duelzagadok.ui.ChatBubble
import ru.tima.duelzagadok.ui.DuoScreen
import ru.tima.duelzagadok.ui.DuoTextField
import ru.tima.duelzagadok.ui.DuoViewModel
import ru.tima.duelzagadok.ui.GhostButton
import ru.tima.duelzagadok.ui.GlassCard
import ru.tima.duelzagadok.ui.Pill
import ru.tima.duelzagadok.ui.theme.DuoColors

@Composable
fun WatchScreen(vm: DuoViewModel) {
    val room by vm.controller.watch.collectAsState()
    val me = vm.controller.myNick.value
    var url by remember { mutableStateOf("") }
    var chat by remember { mutableStateOf("") }
    var currentTime by remember { mutableStateOf(0.0) }

    val r = room
    if (r == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Загрузка «Смотреть вместе»...", color = DuoColors.Muted) }
        return
    }
    val media = WatchLogic.parseUrl(r.url)
    val yt = media as? WatchLogic.Media.YouTube
    val vid = media as? WatchLogic.Media.Video
    val host = vm.controller.isHost()
    var ytView by remember { mutableStateOf<YouTubePlayerView?>(null) }
    var ytPlayer by remember { mutableStateOf<YouTubePlayer?>(null) }
    var ytReady by remember { mutableStateOf(false) }
    var exo by remember { mutableStateOf<ExoPlayer?>(null) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) { exo?.pause() }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer); exo?.release(); exo = null }
    }

    // ExoPlayer для прямых ссылок
    if (vid != null) {
        LaunchedEffect(vid.url) {
            val player = ExoPlayer.Builder(context).build()
            player.setMediaItem(MediaItem.fromUri(vid.url))
            player.prepare()
            exo?.release()
            exo = player
        }
    } else {
        LaunchedEffect(Unit) { exo?.release(); exo = null }
    }

    // YouTube: слушатель добавляется один раз, ролик меняется через loadVideo
    val currentYtId = remember { mutableStateOf(yt?.id) }
    currentYtId.value = yt?.id
    LaunchedEffect(yt != null) {
        if (yt == null) {
            ytReady = false
            return@LaunchedEffect
        }
        val view = ytView ?: return@LaunchedEffect
        view.addYouTubePlayerListener(object : AbstractYouTubePlayerListener() {
            override fun onReady(player: YouTubePlayer) {
                ytPlayer = player
                ytReady = true
                currentYtId.value?.let { player.loadVideo(it, 0f) }
            }
            override fun onCurrentSecond(player: YouTubePlayer, second: Float) {
                currentTime = second.toDouble()
            }
        })
    }
    LaunchedEffect(yt?.id) {
        val id = yt?.id ?: return@LaunchedEffect
        if (ytReady) {
            ytPlayer?.loadVideo(id, 0f)
        }
    }

    // синхронизация: хост проверяет свою позицию, гость подтягивает тайм
    LaunchedEffect(r.seq, r.updatedAt, r.playing, r.url) {
        val target = WatchLogic.hostNow(r.playing, r.time, r.rate, r.updatedAt, System.currentTimeMillis())
        val player = ytPlayer
        if (ytReady && player != null) {
            player.seekTo(target.toFloat())
            if (r.playing) player.play() else player.pause()
        }
        val ex = exo
        if (ex != null && vid != null) {
            if (kotlin.math.abs(ex.currentPosition / 1000.0 - target) > 1.2) ex.seekTo((target * 1000).toLong())
            ex.playWhenReady = r.playing
        }
    }
    // обновление позиции для кнопок синхронизации
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            if (exo != null) {
                currentTime = (exo?.currentPosition ?: 0) / 1000.0
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("Комната: ${r.key}")
            Pill("Вы: ${r.players.getOrNull(vm.controller.myRole.value)?.ifEmpty { null } ?: "Игрок"}")
            Pill(if (r.playing) "Идёт" else "Пауза")
            Spacer(Modifier.weight(1f))
            GhostButton("В меню") { vm.controller.leaveToMenu(); vm.screen.value = DuoScreen.Menu }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DuoTextField(url, { url = it }, "Вставьте ссылку на YouTube или видео (.mp4/.webm)", Modifier.weight(1f), onImeAction = {
                if (url.isNotBlank()) { vm.controller.watchSetUrl(url); url = "" }
            })
            AccentButton("Включить") {
                if (url.isNotBlank()) { vm.controller.watchSetUrl(url); url = "" }
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(DuoColors.BgDeep),
            contentAlignment = Alignment.Center
        ) {
            if (yt != null) {
                AndroidView(
                    factory = { ctx ->
                        val view = YouTubePlayerView(ctx)
                        ytView = view
                        view
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else if (vid != null) {
                AndroidView(
                    factory = { ctx ->
                        val view = PlayerView(ctx)
                        view.player = exo
                        view
                    },
                    update = { it.player = exo },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text("Вставьте ссылку на видео — оно загрузится у обоих", color = DuoColors.Muted)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            if (r.url.isEmpty()) "Видео не выбрано" else
                (if (r.kind == "yt") "YouTube" else "Видео") + " · " + WatchLogic.hostNow(r.playing, r.time, r.rate, r.updatedAt, System.currentTimeMillis()).toInt() + "с",
            color = DuoColors.Muted, fontSize = 12.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
            AccentButton("▶ / ⏸") {
                vm.controller.watchAction(GameControllerPatch.toggle(r, currentTime, host))
            }
            GhostButton("−10с") { vm.controller.watchAction(GameControllerPatch.seek(r, maxOf(0.0, currentTime - 10), host)) }
            GhostButton("+10с") { vm.controller.watchAction(GameControllerPatch.seek(r, currentTime + 10, host)) }
            GhostButton("Синхронизировать") { vm.controller.watchAction(GameControllerPatch.sync(r, currentTime, host)) }
        }
        Spacer(Modifier.height(10.dp))
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column {
                Text("Чат", color = DuoColors.Text)
                r.messages.forEach { m -> ChatBubble(m.nick ?: "", m.text ?: "", mine = m.nick == me, kind = m.kind) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DuoTextField(chat, { chat = it }, "Сообщение...", Modifier.weight(1f), onImeAction = {
                        if (chat.isNotBlank()) { vm.controller.watchSendChat(chat); chat = "" }
                    })
                    AccentButton("➤") { if (chat.isNotBlank()) { vm.controller.watchSendChat(chat); chat = "" } }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

object GameControllerPatch {
    fun toggle(r: ru.tima.duelzagadok.core.WatchRoom, cur: Double, host: Boolean) =
        ru.tima.duelzagadok.core.GameController.WatchPatch(
            playing = !r.playing, time = cur, updatedAt = System.currentTimeMillis()
        )
    fun seek(r: ru.tima.duelzagadok.core.WatchRoom, t: Double, host: Boolean) =
        ru.tima.duelzagadok.core.GameController.WatchPatch(time = t, updatedAt = System.currentTimeMillis())
    fun sync(r: ru.tima.duelzagadok.core.WatchRoom, cur: Double, host: Boolean) =
        if (host) ru.tima.duelzagadok.core.GameController.WatchPatch(time = cur, playing = r.playing, updatedAt = System.currentTimeMillis())
        else ru.tima.duelzagadok.core.GameController.WatchPatch(time = cur, updatedAt = System.currentTimeMillis())
}
