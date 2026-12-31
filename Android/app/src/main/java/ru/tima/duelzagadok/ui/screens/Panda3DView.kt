package ru.tima.duelzagadok.ui.screens

import android.content.Context
import android.util.Log
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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

private const val TAG = "Pet3D"
private const val FOV_DEGREES = 30.0
private const val FRAME_INTERVAL_NANOS = 33_000_000L // ~30 fps
private const val PET_HEIGHT = 1.9f
// Камера смотрит на (0, 0.9, 0) с расстояния 4.1; на плоскости z=0
// полувысота видимой области = 4.1 * tan(15°) ≈ 1.099.
private const val VIEW_HALF_HEIGHT = 1.099f

/**
 * 3D-сцена с питомцами (одна модель на слот). В главном меню один питомец по
 * центру, в лобби — питомец хоста и питомец гостя рядом.
 * Движок Filament один на процесс; при смене экрана/питомца сцена не
 * пересоздаётся, меняются только модели.
 */
@Composable
fun Pet3DView(
    stage: List<StagePet>,
    modifier: Modifier = Modifier
) {
    var failed by remember { mutableStateOf(false) }
    val viewRef = remember { PetViewRef() }
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(stage) {
        PetFilament.setStage(stage)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> PetFilament.resume()
                Lifecycle.Event.ON_STOP -> PetFilament.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (failed) return

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val view = TextureView(ctx).apply { isOpaque = false }
            viewRef.view = view
            if (!PetFilament.attach(ctx, view)) failed = true
            view
        },
        onRelease = {
            viewRef.view?.let { PetFilament.detach(it) }
            viewRef.view = null
        }
    )
}

private class PetViewRef {
    var view: TextureView? = null
}

private object PetFilament {
    private var controller: Pet3DController? = null
    private var currentView: TextureView? = null
    private var pendingStage: List<StagePet> = listOf(StagePet(PetKind.Panda))

    fun setStage(stage: List<StagePet>) {
        pendingStage = stage
        controller?.let { if (it.isAlive) it.setStage(stage) }
    }

    fun attach(context: Context, view: TextureView): Boolean {
        val existing = controller
        if (existing != null && existing.isAlive) {
            currentView = view
            existing.attachTo(context, view)
            existing.setStage(pendingStage)
            existing.start()
            return true
        }
        val c = Pet3DController(context)
        if (!c.setup()) {
            c.release()
            return false
        }
        controller = c
        currentView = view
        c.attachTo(context, view)
        c.setStage(pendingStage)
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

    /** Один тап по питомцу: реакция (шаг назад, злость) и затем другой танец. */
    fun tap(slot: Int = 0) { controller?.tap(slot) }
}

/** Тап по 3D-питомцу в текущей сцене (0 — хозяин, 1 — гость). */
fun petTap(slot: Int = 0) { PetFilament.tap(slot) }

private class PetSlot(
    var kind: PetKind,
    var stage: StagePet,
    var asset: FilamentAsset,
    var animator: Animator?,
    var danceIndices: List<Int>,
    var reactionIndex: Int,
    var variant: Int = 0,
    var currentIndex: Int = 0,
    var startNanos: Long = 0L,
    var inReaction: Boolean = false,
    var reactionRequested: Boolean = false,
    var reactionEndNanos: Long = 0L
)

private class Pet3DController(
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
    private var indirectLight: IndirectLight? = null
    private val lightEntities = ArrayList<Int>()
    private var frameHelper: ChoreographerHelper? = null
    private var lastRenderNanos = 0L
    private var started = false
    private var released = false
    private val slots = ArrayList<PetSlot>()
    private var stage: List<StagePet>? = null
    private var aspect = 1f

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
            aspect = width.toFloat() / height.toFloat()
            applyLayout()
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

    /** Отвязывает рендер от TextureView, оставляя движок и сцену живыми. */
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
            c.lookAt(0.0, 0.95, 4.1, 0.0, 0.90, 0.0, 0.0, 1.0, 0.0)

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

            val provider = UbershaderProvider(e)
            materialProvider = provider
            assetLoader = AssetLoader(e, provider, EntityManager.get())
            resourceLoader = ResourceLoader(e, true)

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
            Log.e(TAG, "Не удалось поднять 3D-рендер питомцев", t)
            release()
            false
        }
    }

    /** Полная замена сцены питомцев: набор моделей и их позиций. */
    fun setStage(newStage: List<StagePet>) {
        if (!isAlive) return
        val same = newStage == stage && slots.size == newStage.size
        if (same) return
        stage = newStage
        clearSlots()
        val s = scene ?: return
        val loader = assetLoader ?: return
        val rl = resourceLoader ?: return
        val e = engine ?: return
        for (sp in newStage) {
            try {
                val bytes = context.resources.openRawResource(sp.kind.raw)
                    .use { it.readBytes() }
                val a = loader.createAsset(ByteBuffer.wrap(bytes)) ?: continue
                rl.loadResources(a)
                a.releaseSourceData()
                s.addEntities(a.entities)

                val anim = a.instance.animator
                val names = (0 until anim.animationCount).map { anim.getAnimationName(it) }
                val base = names.indexOfFirst { it == "mixamo.com" }
                    .let { if (it >= 0) it else names.indexOfFirst { it == "dance" }.let { d -> if (d >= 0) d else 0 } }
                val second = names.indexOfFirst { it == "dance_reverse" || it == "dance2" }
                val reaction = names.indexOfFirst { it == "reaction" }
                val dances = buildList {
                    if (anim.animationCount > 0) add(base)
                    if (second >= 0) add(second)
                }
                slots.add(
                    PetSlot(
                        kind = sp.kind,
                        stage = sp,
                        asset = a,
                        animator = anim,
                        danceIndices = dances,
                        reactionIndex = reaction,
                        currentIndex = dances.firstOrNull() ?: 0
                    )
                )
            } catch (t: Throwable) {
                Log.e(TAG, "Не удалось загрузить питомца ${sp.kind.id}", t)
            }
        }
        applyLayout()
    }

    /** Расставляет питомцев по сцене: X — в долях половины ширины экрана. */
    private fun applyLayout() {
        val e = engine ?: return
        val tm = e.transformManager
        slots.forEach { slot ->
            val sp = slot.stage
            val sy = if (sp.kind.modelHeight > 0.01f) (PET_HEIGHT * sp.scale) / sp.kind.modelHeight else 1f
            val tx = sp.x * VIEW_HALF_HEIGHT * aspect
            val ty = -sy * sp.kind.footY
            val m = floatArrayOf(
                sy, 0f, 0f, 0f,
                0f, sy, 0f, 0f,
                0f, 0f, sy, 0f,
                tx, ty, 0f, 1f
            )
            runCatching {
                val inst = tm.getInstance(slot.asset.instance.root)
                if (inst != 0) tm.setTransform(inst, m)
            }
        }
    }

    private fun clearSlots() {
        val s = scene
        val loader = assetLoader
        slots.forEach { slot ->
            runCatching { s?.removeEntities(slot.asset.entities) }
            runCatching { loader?.destroyAsset(slot.asset) }
        }
        slots.clear()
    }

    fun tap(slotIndex: Int) {
        val slot = slots.getOrNull(slotIndex) ?: return
        val size = slot.danceIndices.size
        if (size > 0) slot.variant = (slot.variant + 1) % size
        slot.reactionRequested = true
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
            slots.forEach { slot ->
                val a = slot.animator ?: return@forEach
                if (a.animationCount > 0) {
                    if (slot.reactionRequested) {
                        slot.reactionRequested = false
                        if (slot.reactionIndex >= 0) {
                            slot.inReaction = true
                            slot.currentIndex = slot.reactionIndex
                            slot.startNanos = frameTimeNanos
                            val rd = a.getAnimationDuration(slot.reactionIndex)
                            slot.reactionEndNanos = frameTimeNanos + (rd * 1_000_000_000f).toLong()
                        } else {
                            slot.currentIndex = slot.danceIndices.getOrElse(slot.variant % slot.danceIndices.size.coerceAtLeast(1)) { 0 }
                            slot.startNanos = frameTimeNanos
                        }
                    }
                    if (slot.inReaction && frameTimeNanos >= slot.reactionEndNanos) {
                        slot.inReaction = false
                        slot.currentIndex = slot.danceIndices.getOrElse(slot.variant % slot.danceIndices.size.coerceAtLeast(1)) { 0 }
                        slot.startNanos = frameTimeNanos
                    }
                    if (slot.startNanos == 0L) slot.startNanos = frameTimeNanos
                    val dur = a.getAnimationDuration(slot.currentIndex).takeIf { it > 0.001f } ?: 1.03f
                    val raw = (frameTimeNanos - slot.startNanos) / 1_000_000_000f
                    val t = if (slot.inReaction) raw.coerceAtMost(dur) else raw % dur
                    a.applyAnimation(slot.currentIndex, t)
                    a.updateBoneMatrices()
                }
            }

            if (r.beginFrame(sc, frameTimeNanos)) {
                r.render(v)
                r.endFrame()
                lastRenderNanos = frameTimeNanos
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Ошибка кадра 3D-питомцев", t)
        }
    }

    fun release() {
        if (released) return
        released = true
        runCatching { frameHelper?.remove() }
        frameHelper = null
        runCatching { displayHelper?.detach() }
        runCatching { uiHelper?.detach() }
        clearSlots()
        val e = engine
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
        val s = scene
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
