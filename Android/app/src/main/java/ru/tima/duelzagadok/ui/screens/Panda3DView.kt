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
    private var pendingStage: List<StagePet> = listOf(StagePet(PetKind.Cat))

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

    /** Один тап по питомцу: реакция (шаг назад, злость) и затем текущая анимация. */
    fun tap(slot: Int = 0) { controller?.tap(slot) }

    /** Сменить анимацию питомца (idle/dance/waltz/lezginka/somersault/sleep). */
    fun setAnim(slot: Int, anim: String) { controller?.setAnim(slot, anim) }

    /** Сменить наряд питомца ("", "hat", "cap", "glasses", "scarf"). */
    fun setOutfit(slot: Int, outfit: String) { controller?.setOutfit(slot, outfit) }

    /** Проиграть действие один раз и вернуться к покою. */
    fun trigger(slot: Int, anim: String) { controller?.trigger(slot, anim) }
}

/** Тап по 3D-питомцу в текущей сцене (0 — хозяин, 1 — гость). */
fun petTap(slot: Int = 0) { PetFilament.tap(slot) }

/** Смена анимации 3D-питомца (слот 0 — хозяин, 1 — гость). */
fun petSetAnim(slot: Int, anim: String) { PetFilament.setAnim(slot, anim) }

/** Смена наряда 3D-питомца. */
fun petSetOutfit(slot: Int, outfit: String) { PetFilament.setOutfit(slot, outfit) }

/** Разовое действие питомца (еда, прыжок, голос): проиграть и вернуться к покою. */
fun petTrigger(slot: Int, anim: String) { PetFilament.trigger(slot, anim) }

private class PetSlot(
    var kind: PetKind,
    var stage: StagePet,
    var asset: FilamentAsset,
    var animator: Animator?,
    var clipIndices: Map<String, Int>,
    var currentClip: String = PET_IDLE,
    var currentIndex: Int = 0,
    var startNanos: Long = 0L,
    var oneShot: Boolean = false,
    var oneShotEndNanos: Long = 0L,
    var pendingClip: String? = null,
    var outfit: String = "",
    var outfitEntities: Map<String, IntArray> = emptyMap(),
    var lastOutfit: String? = null
)

private const val PET_IDLE = "idle"
private const val PET_REACTION = "reaction"
private const val PET_SLEEP = "sleep"
private const val PET_SOMERSAULT = "somersault"
private const val PET_SIT = "sit"
private const val PET_EAT = "eat"
private const val PET_JUMP = "jump"
private const val PET_WALK = "walk"
private const val PET_CALL = "call"
private const val PET_RUN = "run"
private const val PET_HIT = "hit"
private const val PET_FLY = "fly"
// Эмоции (клипы, собранные из поз модели: уши/голова/хвост/веки/пасть)
val PET_EMOTIONS: List<Pair<String, String>> = listOf(
    "happy" to "Радость",
    "sad" to "Грусть",
    "hungry" to "Голоден",
    "angry" to "Злость",
    "curious" to "Любопытство",
    "sleepy" to "Сонный"
)

/** Действия живого питомца (модели Vuena: кот, лиса, сова). */
val PET_LIVING_ANIMS: List<Pair<String, String>> = listOf(
    "idle" to "Покой",
    "sit" to "Сидеть",
    "sleep" to "Спать",
    "walk" to "Гулять",
    "jump" to "Прыжок",
    "eat" to "Есть",
    "call" to "Голос",
    "run" to "Бег",
    "hit" to "Обиделся"
)

/** Действия Gobkit-питомцев (у них нет отдельного «сидеть»). */
val PET_GOB_ANIMS: List<Pair<String, String>> = listOf(
    "idle" to "Покой",
    "sleep" to "Спать",
    "walk" to "Гулять",
    "run" to "Бег",
    "jump" to "Прыжок",
    "eat" to "Есть",
    "call" to "Голос",
    "hit" to "Кусь"
)

/** Список действий для конкретного питомца. */
fun petActionsFor(kind: PetKind): List<Pair<String, String>> =
    if (kind.vuena) PET_LIVING_ANIMS else PET_GOB_ANIMS

/** Наряды питомца. */
val PET_OUTFITS: List<Pair<String, String>> = listOf(
    "" to "Без наряда",
    "hat" to "Шапка",
    "cap" to "Колпак",
    "glasses" to "Очки",
    "scarf" to "Шарф"
)

private val OUTFIT_ENTITIES: Map<String, List<String>> = mapOf(
    "hat" to listOf("OutfitHat"),
    "cap" to listOf("OutfitCap"),
    "glasses" to listOf("OutfitGlasses"),
    "scarf" to listOf("OutfitScarf")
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
        // Те же питомцы в том же количестве — перезагружать модели не нужно:
        // меняем только позицию/масштаб и (если изменились) анимацию/наряд.
        val sameKinds = newStage.size == slots.size &&
            slots.indices.all { slots[it].kind == newStage[it].kind }
        if (sameKinds) {
            stage = newStage
            slots.forEachIndexed { i, s ->
                val sp = newStage[i]
                val styleChanged = s.stage.anim != sp.anim || s.stage.outfit != sp.outfit
                s.stage = sp
                if (styleChanged) {
                    if (!s.oneShot) applyAnim(s, sp.anim)
                    s.outfit = sp.outfit
                    applyOutfit(s)
                }
            }
            applyLayout()
            return
        }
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
                val a = loader.createAsset(ByteBuffer.wrap(bytes))
                if (a == null) {
                    Log.e(TAG, "createAsset вернул null для ${sp.kind.id} (${bytes.size} байт)")
                    continue
                }
                rl.loadResources(a)
                a.releaseSourceData()
                s.addEntities(a.entities)

                val anim = a.instance.animator
                val names = (0 until anim.animationCount).map { anim.getAnimationName(it) }
                // Именованные клипы из нового рига (idle/dance/waltz/lezginka/somersault/sleep/reaction).
                // Для старых танцующих моделей — подстраховка на mixamo/dance.
                val clips = LinkedHashMap<String, Int>()
                for ((key, clipName) in listOf(
                    PET_IDLE to "idle", "dance" to "dance", "waltz" to "waltz",
                    "lezginka" to "lezginka", PET_SOMERSAULT to "somersault",
                    PET_SLEEP to "sleep", PET_REACTION to "reaction",
                    PET_SIT to "sit", PET_EAT to "eat", PET_JUMP to "jump",
                    PET_WALK to "walk", PET_CALL to "call", PET_RUN to "run",
                    PET_HIT to "hit", PET_FLY to "fly", "idle_alt" to "idle_alt",
                    "happy" to "happy", "sad" to "sad", "hungry" to "hungry",
                    "angry" to "angry", "curious" to "curious", "sleepy" to "sleepy"
                )) {
                    val idx = names.indexOfFirst { it == clipName }
                    if (idx >= 0) clips[key] = idx
                }
                if (clips.isEmpty() && anim.animationCount > 0) {
                    val base = names.indexOfFirst { it == "mixamo.com" || it == "dance" }.coerceAtLeast(0)
                    clips[PET_IDLE] = base
                    clips["dance"] = base
                    if (names.indexOfFirst { it == "dance_reverse" || it == "dance2" }.also { if (it >= 0) clips["dance2"] = it } >= 0) Unit
                    names.indexOfFirst { it == "reaction" }.takeIf { it >= 0 }?.let { clips[PET_REACTION] = it }
                }
                // У живых питомцев (Vuena) нет клипа reaction — реакцией на тап будет hit.
                if (!clips.containsKey(PET_REACTION)) {
                    clips[PET_HIT]?.let { clips[PET_REACTION] = it }
                }
                val outfitEnts = LinkedHashMap<String, IntArray>()
                for ((key, ents) in OUTFIT_ENTITIES) {
                    val arr = ents.flatMap { a.getEntitiesByName(it).toList() }.toIntArray()
                    if (arr.isNotEmpty()) outfitEnts[key] = arr
                }
                val startClip = if (clips.containsKey(sp.anim)) sp.anim else PET_IDLE
                val slot = PetSlot(
                    kind = sp.kind,
                    stage = sp,
                    asset = a,
                    animator = anim,
                    clipIndices = clips,
                    currentClip = startClip,
                    currentIndex = clips[startClip] ?: clips.values.firstOrNull() ?: 0,
                    outfit = sp.outfit,
                    outfitEntities = outfitEnts
                )
                slots.add(slot)
                // Все наряды по умолчанию скрыты (слой 0), включаются через гардероб.
                slot.lastOutfit = null
                applyOutfit(slot)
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
        val a = slot.animator ?: return
        val idx = slot.clipIndices[PET_REACTION] ?: return
        slot.currentIndex = idx
        slot.startNanos = 0L
        slot.oneShot = true
        slot.pendingClip = slot.currentClip
    }

    private fun applyAnim(slot: PetSlot, anim: String) {
        val idx = slot.clipIndices[anim] ?: slot.clipIndices[PET_IDLE] ?: return
        slot.currentClip = anim
        slot.currentIndex = idx
        slot.startNanos = 0L
        // Разовые: сальто, прыжок, реакция и «голос» — после них возвращаемся к покою.
        // Сон, сидение, еда и ходьба — циклические состояния.
        slot.oneShot = anim == PET_SOMERSAULT || anim == PET_JUMP || anim == PET_REACTION || anim == PET_CALL
        slot.pendingClip = if (slot.oneShot) PET_IDLE else null
    }

    fun setAnim(slotIndex: Int, anim: String) {
        val slot = slots.getOrNull(slotIndex) ?: return
        applyAnim(slot, anim)
    }

    /** Разовая реакция: проигрываем клип один раз и возвращаемся к покою. */
    fun trigger(slotIndex: Int, anim: String) {
        val slot = slots.getOrNull(slotIndex) ?: return
        val idx = slot.clipIndices[anim] ?: return
        slot.currentClip = PET_IDLE
        slot.currentIndex = idx
        slot.startNanos = 0L
        slot.oneShot = true
        slot.pendingClip = PET_IDLE
    }

    fun setOutfit(slotIndex: Int, outfit: String) {
        val slot = slots.getOrNull(slotIndex) ?: return
        slot.outfit = outfit
        applyOutfit(slot)
    }

    private fun applyOutfit(slot: PetSlot) {
        if (slot.lastOutfit == slot.outfit) return
        slot.lastOutfit = slot.outfit
        val e = engine ?: return
        val tm = e.transformManager
        // Наряды в модели лежат с масштабом 0.0001. Показываем/прячем их,
        // меняя масштаб узла (слой видимости не меняет геометрию модели).
        slot.outfitEntities.forEach { (key, ents) ->
            val visible = key == slot.outfit
            val sc = if (visible) 1f else 0.0001f
            ents.forEach { ent ->
                runCatching {
                    val inst = tm.getInstance(ent)
                    if (inst != 0) {
                        val m = tm.getTransform(inst, FloatArray(16))
                        m[0] = sc; m[5] = sc; m[10] = sc
                        tm.setTransform(inst, m)
                    }
                }
            }
        }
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
                    applyOutfit(slot)
                    if (slot.startNanos == 0L) slot.startNanos = frameTimeNanos
                    if (slot.oneShot) {
                        val dur = a.getAnimationDuration(slot.currentIndex).takeIf { it > 0.001f } ?: 1.0f
                        val elapsed = (frameTimeNanos - slot.startNanos) / 1_000_000_000f
                        if (elapsed >= dur) {
                            // Разовая анимация (сальто/реакция) — возвращаемся к выбранной анимации.
                            val pending = slot.pendingClip ?: PET_IDLE
                            slot.oneShot = false
                            val idx = slot.clipIndices[pending] ?: slot.clipIndices[PET_IDLE] ?: slot.currentIndex
                            slot.currentClip = pending
                            slot.currentIndex = idx
                            slot.startNanos = frameTimeNanos
                            slot.pendingClip = null
                        }
                    }
                    val dur = a.getAnimationDuration(slot.currentIndex).takeIf { it > 0.001f } ?: 1.03f
                    val raw = (frameTimeNanos - slot.startNanos) / 1_000_000_000f
                    val t = if (slot.oneShot) raw.coerceAtMost(dur) else raw % dur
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
