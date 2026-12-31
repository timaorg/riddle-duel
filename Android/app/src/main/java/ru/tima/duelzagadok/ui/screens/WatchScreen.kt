package ru.tima.duelzagadok.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import ru.tima.duelzagadok.ui.DuoGlassChipStyle
import ru.tima.duelzagadok.ui.duoGlass
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.text.font.FontWeight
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
import ru.tima.duelzagadok.ui.PillsRow
import ru.tima.duelzagadok.ui.ModeScreen
import ru.tima.duelzagadok.ui.ModeTopBar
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

    var showLink by remember { mutableStateOf(false) }
    LaunchedEffect(r.url) {
        // Как только видео включено/сменилось — окно ввода ссылки закрывается.
        showLink = r.url.isEmpty()
    }

    // Ровно 1 см от края экрана и столько же между видео и чатом.
    val dctx = androidx.compose.ui.platform.LocalContext.current
    val oneCm = with(androidx.compose.ui.platform.LocalDensity.current) {
        ((dctx.resources.displayMetrics.xdpi / 2.54f) / density).dp
    }

    ModeScreen(
        widthFraction = 1f, maxWidth = 3000.dp, horizontalPadding = oneCm, verticalPadding = 2.dp,
        header = {
            Column(modifier = Modifier.fillMaxWidth()) {
                ModeTopBar("Смотреть вместе", onExit = { vm.controller.leaveToMenu() })
            }
        }
    ) { _, _ ->
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(oneCm)
        ) {
            // ===== левая колонка: крупное видео на всю высоту =====
            Box(
                modifier = Modifier.weight(1f).fillMaxHeight()
                    .clip(RoundedCornerShape(14.dp))
                    .background(DuoColors.BgDeep),
                contentAlignment = Alignment.Center
            ) {
                if (yt != null) {
                    AndroidView(
                        factory = { ctx ->
                            // 13.x сама инициализирует плеер с origin = пакет приложения,
                            // поэтому YouTube больше не отвечает ошибкой 152-4.
                            val view = YouTubePlayerView(ctx)
                            ytView = view
                            view
                        },
                        modifier = Modifier.fillMaxSize(),
                        onRelease = { view ->
                            // Уходя с экрана, освобождаем WebView, чтобы видео не звучало в фоне.
                            runCatching { view.release() }
                            if (ytView === view) ytView = null
                            ytReady = false
                            ytPlayer = null
                        }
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
                    Text("Вставьте ссылку на видео — оно загрузится у обоих", color = DuoColors.Muted, fontSize = 13.sp)
                }

                // Кнопки «Синхронизировать» и «Ссылка» — маленькие, в правом нижнем
                // углу видео, чтобы не занимать экран.
                if (!showLink) {
                    Row(
                        modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .duoGlass(RoundedCornerShape(10.dp), DuoGlassChipStyle)
                                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(10.dp))
                                .clickable { vm.controller.watchAction(GameControllerPatch.sync(r, currentTime, host)) }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text("⟳ Синхронизировать", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Box(
                            modifier = Modifier
                                .duoGlass(RoundedCornerShape(10.dp), DuoGlassChipStyle)
                                .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(10.dp))
                                .clickable { showLink = true }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text("🔗 Ссылка", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    // Ввод ссылки поверх окна видео.
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(0.78f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xE60B1020))
                            .padding(12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Ссылка на видео", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DuoTextField(url, { url = it }, "YouTube или .mp4/.webm", Modifier.weight(1f), onImeAction = {
                                    if (url.isNotBlank()) {
                                        vm.controller.watchSetUrl(url); url = ""; showLink = false
                                    }
                                })
                                AccentButton("Включить") {
                                    if (url.isNotBlank()) {
                                        vm.controller.watchSetUrl(url); url = ""; showLink = false
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // ===== правая колонка: чат, прокручивается только список сообщений =====
            GlassCard(
                modifier = Modifier.width(200.dp).fillMaxHeight()
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Text("💬 Чат", color = DuoColors.Text, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Column(
                        modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    ) {
                        r.messages.forEach { m -> ChatBubble(m.nick ?: "", m.text ?: "", mine = m.nick == me, kind = m.kind) }
                    }
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DuoTextField(chat, { chat = it }, "Сообщение...", Modifier.weight(1f), onImeAction = {
                            if (chat.isNotBlank()) { vm.controller.watchSendChat(chat); chat = "" }
                        })
                        AccentButton("➤") { if (chat.isNotBlank()) { vm.controller.watchSendChat(chat); chat = "" } }
                    }
                }
            }
        }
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
