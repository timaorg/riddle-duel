package ru.tima.duelzagadok.ui.screens

import android.content.Context
import android.util.Log
import android.view.Surface
import android.view.TextureView
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.IndirectLight
import com.google.android.filament.LightManager
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.Viewport
import com.google.android.filament.android.ChoreographerHelper
import com.google.android.filament.android.DisplayHelper
import com.google.android.filament.android.FilamentHelper
import com.google.android.filament.android.UiHelper
import com.google.android.filament.gltfio.Animator
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.View as FilamentView
import java.nio.ByteBuffer

private const val TAG = "Panda3D"
private const val FOV_DEGREES = 30.0
private const val FRAME_INTERVAL_NANOS = 33_000_000L // ~30 fps: питомец небольшой, экономии батарею
private const val DEFAULT_ANIMATION = 1.033f

/**
 * Настоящий 3D-рендер панды из GLB (res/raw/panda_dance.glb) через Filament.
 * Компонент рисует TextureView с прозрачным фоном, крутит родную анимацию модели
 * (риг Mixamo) и сам живёт по жизненному циклу владельца.
 * Если 3D-инициализация не поднялась — откатываемся к статичной картинке.
 */
@Composable
fun Panda3DView(modifier: Modifier = Modifier) {
    var failed by remember { mutableStateOf(false) }
    val viewRef = remember { PandaViewRef() }

    if (failed) {
        Image(
            painter = painterResource(id = ru.tima.duelzagadok.R.drawable.panda),
            contentDescription = "Панда",
            contentScale = ContentScale.Fit,
            modifier = modifier
        )
        return
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> PandaFilament.resume()
                Lifecycle.Event.ON_STOP -> PandaFilament.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val view = TextureView(ctx).apply { isOpaque = false }
            viewRef.view = view
            if (!PandaFilament.attach(ctx, view)) failed = true
            view
        },
        onRelease = {
            viewRef.view?.let { PandaFilament.detach(it) }
            viewRef.view = null
        }
    )
}

private class PandaViewRef {
    var view: TextureView? = null
}

/**
 * Один Filament-рендер на процесс. При уходе с главного экрана движок НЕ
 * уничтожается (повторное создание/разрушение Engine и есть источник нативных
 * падений), а лишь отвязывается от TextureView; при возврате на главную
 * экран рендер подключается к новому TextureView.
 */
private object PandaFilament {
    private var controller: PandaFilamentController? = null
    private var currentView: TextureView? = null

    fun attach(context: Context, view: TextureView): Boolean {
        val existing = controller
        if (existing != null && existing.isAlive) {
            currentView = view
            existing.attachTo(context, view)
            existing.start()
            return true
        }
        val c = PandaFilamentController(context)
        if (!c.setup()) {
            c.release()
            return false
        }
        controller = c
        currentView = view
        c.attachTo(context, view)
        c.start()
        return true
    }

    fun detach(view: TextureView) {
        if (currentView !== view) return
        currentView = null
        controller?.detach()
    }

    fun pause() { controller?.stop() }
    fun resume() { if (currentView != null) controller?.start() }
    fun nextAnimation() { controller?.nextAnimation() }
}

/** Один тап по 3D-питомцу: реакция (шаг назад, тряска головой) и смена танца. */
fun pandaPetTap() {
    PandaFilament.nextAnimation()
}

private class PandaFilamentController(
    private var context: Context
) {
    private var textureView: TextureView? = null
    private var engine: Engine? = null
    private var renderer: Renderer? = null
    private var scene: Scene? = null
    private var filamentView: FilamentView? = null
    private var camera: Camera? = null
    private var uiHelper: UiHelper? = null
    private var displayHelper: DisplayHelper? = null
    private var swapChain: SwapChain? = null
    private var assetLoader: AssetLoader? = null
    private var materialProvider: UbershaderProvider? = null
    private var resourceLoader: ResourceLoader? = null
    private var asset: FilamentAsset? = null
    private var animator: Animator? = null
    private var indirectLight: IndirectLight? = null
    private val lightEntities = ArrayList<Int>()
    private var frameHelper: ChoreographerHelper? = null
    private var animationStartNanos = 0L
    private var lastRenderNanos = 0L
    private var started = false
    private var released = false
    private var danceAnimIndices: List<Int> = listOf(0)
    private var danceVariant = 0
    private var reactionAnimIndex = -1
    private var reactionRequested = false
    private var reactionEndNanos = 0L
    private var inReaction = false
    private var currentAnimIndex = 0

    private val surfaceCallback = object : UiHelper.RendererCallback {
        override fun onNativeWindowChanged(surface: Surface) {
            val e = engine ?: return
            val u = uiHelper ?: return
            swapChain?.let { e.destroySwapChain(it) }
            swapChain = e.createSwapChain(surface, u.swapChainFlags)
            val r = renderer
            if (r != null) {
                textureView?.display?.let { displayHelper?.attach(r, it) }
            }
        }

        override fun onDetachedFromSurface() {
            val e = engine ?: return
            displayHelper?.detach()
            swapChain?.let {
                e.destroySwapChain(it)
                e.flushAndWait()
                swapChain = null
            }
        }

        override fun onResized(width: Int, height: Int) {
            if (width <= 0 || height <= 0) return
            val v = filamentView ?: return
            val c = camera ?: return
            v.viewport = Viewport(0, 0, width, height)
            c.setProjection(FOV_DEGREES, width.toDouble() / height.toDouble(), 0.1, 100.0, Camera.Fov.VERTICAL)
            engine?.let { FilamentHelper.synchronizePendingFrames(it) }
        }
    }

    val isAlive: Boolean get() = engine != null && !released

    fun attachTo(context: Context, view: TextureView) {
        this.context = context
        this.textureView = view
        lastRenderNanos = 0L
        uiHelper?.attachTo(view)
    }

    /** Отвязывает рендер от TextureView, но оставляет движок и сцену живыми. */
    fun detach() {
        stop()
        displayHelper?.detach()
        try { uiHelper?.detach() } catch (_: Throwable) {}
        textureView = null
    }

    fun setup(): Boolean {
        return try {
            Gltfio.init()
            val e = Engine.create()
            engine = e
            if (e.hasUnrecoverableFailure()) error("Filament engine failed")
            val r = e.createRenderer()
            renderer = r
            val s = e.createScene()
            scene = s
            val v = e.createView()
            filamentView = v
            val c = e.createCamera(e.entityManager.create())
            camera = c

            v.scene = s
            v.camera = c
            val msaa = v.multiSampleAntiAliasingOptions
            msaa.enabled = true
            msaa.sampleCount = 4
            v.multiSampleAntiAliasingOptions = msaa

            c.setExposure(16f, 1f / 125f, 100f)
            c.setProjection(FOV_DEGREES, 1.0, 0.1, 100.0, Camera.Fov.VERTICAL)
            // Персонаж ~1.98 юнита в высоту, смотрит в +Z (на камеру)
            c.lookAt(0.02, 1.0, 4.3, 0.02, 0.98, 0.0, 0.0, 1.0, 0.0)

            val clear = r.clearOptions
            clear.clear = true
            clear.clearColor = doubleArrayOf(0.0, 0.0, 0.0, 0.0)
            r.clearOptions = clear

            // Тёплый ключевой свет сверху-спереди
            val light = e.entityManager.create()
            lightEntities.add(light)
            LightManager.Builder(LightManager.Type.SUN)
                .color(1.0f, 0.98f, 0.94f)
                .intensity(70_000f)
                .direction(0.35f, -0.75f, -0.55f)
                .castShadows(false)
                .build(e, light)
            s.addEntity(light)

            // Прохладная заполняющая подсветка спереди-слева
            val fill = e.entityManager.create()
            lightEntities.add(fill)
            LightManager.Builder(LightManager.Type.SUN)
                .color(0.72f, 0.82f, 1.0f)
                .intensity(22_000f)
                .direction(-0.7f, -0.25f, -0.65f)
                .castShadows(false)
                .build(e, fill)
            s.addEntity(fill)

            // Мягкая заливка через SH (одинаковая со всех сторон)
            val sh = FloatArray(27)
            sh[0] = 0.8f
            sh[1] = 0.8f
            sh[2] = 0.8f
            val ibl = IndirectLight.Builder()
                .irradiance(3, sh)
                .intensity(12_000f)
                .build(e)
            indirectLight = ibl
            s.indirectLight = ibl

            // GLB из res/raw
            val bytes = context.resources.openRawResource(ru.tima.duelzagadok.R.raw.panda_dance)
                .use { it.readBytes() }
            val provider = UbershaderProvider(e)
            materialProvider = provider
            val loader = AssetLoader(e, provider, EntityManager.get())
            assetLoader = loader
            val a = loader.createAsset(ByteBuffer.wrap(bytes)) ?: error("createAsset returned null")
            asset = a
            val rl = ResourceLoader(e, true)
            resourceLoader = rl
            rl.loadResources(a)
            a.releaseSourceData()
            s.addEntities(a.entities)
            val anim = a.instance.animator
            animator = anim
            runCatching {
                val names = (0 until anim.animationCount).map { anim.getAnimationName(it) }
                val base = names.indexOfFirst { it == "mixamo.com" }.let { if (it >= 0) it else 0 }
                val mirror = names.indexOfFirst { it == "dance_reverse" }
                danceAnimIndices = buildList {
                    add(base)
                    if (mirror >= 0) add(mirror)
                }
                reactionAnimIndex = names.indexOfFirst { it == "reaction" }
                currentAnimIndex = danceAnimIndices[0]
            }

            val uh = UiHelper(UiHelper.ContextErrorPolicy.DONT_CHECK)
            uh.isOpaque = false
            uh.renderCallback = surfaceCallback
            uiHelper = uh
            displayHelper = DisplayHelper(context)

            val helper = ChoreographerHelper(object : ChoreographerHelper.Callback {
                override fun onFrame(frameTimeNanos: Long) {
                    renderFrame(frameTimeNanos)
                }

                override fun onFrame(frameTimeNanos: Long, frameData: Any?) {
                    renderFrame(frameTimeNanos)
                }
            })
            helper.setRenderer(r)
            frameHelper = helper
            true
        } catch (t: Throwable) {
            Log.e(TAG, "Не удалось поднять 3D-рендер панды", t)
            release()
            false
        }
    }

    /** Тап по питомцу: короткая реакция (шаг назад + тряска головой), затем танец меняется. */
    fun nextAnimation() {
        val size = danceAnimIndices.size
        if (size > 0) danceVariant = (danceVariant + 1) % size
        reactionRequested = true
    }

    fun start() {
        if (released || started) return
        started = true
        frameHelper?.post()
    }

    fun stop() {
        if (!started) return
        started = false
        frameHelper?.remove()
    }

    private fun renderFrame(frameTimeNanos: Long) {
        if (released) return
        val r = renderer ?: return
        val u = uiHelper ?: return
        if (!u.isReadyToRender) return
        val sc = swapChain ?: return
        val v = filamentView ?: return
        if (lastRenderNanos != 0L && frameTimeNanos - lastRenderNanos < FRAME_INTERVAL_NANOS) return

        try {
            animator?.let { a ->
                if (a.animationCount > 0) {
                    if (reactionRequested) {
                        reactionRequested = false
                        if (reactionAnimIndex >= 0) {
                            inReaction = true
                            currentAnimIndex = reactionAnimIndex
                            animationStartNanos = frameTimeNanos
                            val rd = a.getAnimationDuration(reactionAnimIndex)
                            reactionEndNanos = frameTimeNanos + (rd * 1_000_000_000f).toLong()
                        } else {
                            currentAnimIndex = danceAnimIndices[danceVariant % danceAnimIndices.size]
                            animationStartNanos = frameTimeNanos
                        }
                    }
                    if (inReaction && frameTimeNanos >= reactionEndNanos) {
                        inReaction = false
                        currentAnimIndex = danceAnimIndices[danceVariant % danceAnimIndices.size]
                        animationStartNanos = frameTimeNanos
                    }
                    if (animationStartNanos == 0L) animationStartNanos = frameTimeNanos
                    val dur = a.getAnimationDuration(currentAnimIndex).takeIf { it > 0.001f } ?: DEFAULT_ANIMATION
                    val raw = (frameTimeNanos - animationStartNanos) / 1_000_000_000f
                    val t = if (inReaction) raw.coerceAtMost(dur) else raw % dur
                    a.applyAnimation(currentAnimIndex, t)
                    a.updateBoneMatrices()
                }
            }

            if (r.beginFrame(sc, frameTimeNanos)) {
                r.render(v)
                r.endFrame()
                lastRenderNanos = frameTimeNanos
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Ошибка кадра 3D-панды", t)
        }
    }

    fun release() {
        if (released) return
        released = true
        runCatching { frameHelper?.remove() }
        frameHelper = null
        runCatching { displayHelper?.detach() }
        runCatching { uiHelper?.detach() }
        val e = engine
        val s = scene
        val a = asset
        runCatching { a?.let { s?.removeEntities(it.entities); assetLoader?.destroyAsset(it) } }
        asset = null
        animator = null
        runCatching { resourceLoader?.destroy() }
        resourceLoader = null
        runCatching { materialProvider?.let { it.destroyMaterials(); it.destroy() } }
        materialProvider = null
        runCatching { assetLoader?.destroy() }
        assetLoader = null
        runCatching { indirectLight?.let { e?.destroyIndirectLight(it) } }
        indirectLight = null
        runCatching { if (e != null) lightEntities.forEach { e.destroyEntity(it); EntityManager.get().destroy(it) } }
        lightEntities.clear()
        runCatching { swapChain?.let { e?.destroySwapChain(it); e?.flushAndWait() } }
        swapChain = null
        if (e != null) {
            runCatching { renderer?.let { e.destroyRenderer(it) } }
            runCatching { filamentView?.let { e.destroyView(it) } }
            runCatching { s?.let { e.destroyScene(it) } }
            runCatching {
                camera?.let {
                    e.destroyCameraComponent(it.entity)
                    EntityManager.get().destroy(it.entity)
                }
            }
            runCatching { e.destroy() }
        }
        renderer = null
        filamentView = null
        scene = null
        camera = null
        uiHelper = null
        displayHelper = null
        textureView = null
        engine = null
    }
}
