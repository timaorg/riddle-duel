package ru.tima.duelzagadok.core

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import ru.tima.duelzagadok.game.CheckersBoard
import ru.tima.duelzagadok.game.CheckersLogic
import ru.tima.duelzagadok.game.GameData
import ru.tima.duelzagadok.game.RiddleLogic
import ru.tima.duelzagadok.game.TodLogic
import ru.tima.duelzagadok.game.WatchLogic
import ru.tima.duelzagadok.game.WordsLogic
import kotlin.random.Random

enum class Mode(val id: String, val prefix: String) {
    Riddle("riddle", "RDL"),
    Checkers("checkers", "CHK"),
    Words("words", "WRD"),
    TruthOrDare("truthOrDare", "TOD"),
    Watch("watch", "WCH")
}

data class OverlayResult(val correct: Boolean, val answer: String, val custom: String, val seq: Int)

/** Живые питомцы (Vuena + Gobkit) и их действия. */
private val LIVING_PETS = setOf(
    "cat", "fox", "owl",
    "corgi", "dingo", "hare", "hedgehog", "koala", "lion", "tiger", "zebra",
    "ostrich", "mole", "beaver", "bull", "elephant", "red_panda", "chihuahua",
    "squirrel", "glass_frog", "penguin"
)
/** Модели Vuena: у них есть наряды, «сидеть» и полёт совы. */
private val VUENA_PETS = setOf("cat", "fox", "owl")
private val VUENA_ANIMS = setOf(
    "idle", "sit", "sleep", "walk", "jump", "eat", "call", "run", "hit", "fly", "idle_alt",
    "happy", "sad", "hungry", "angry", "curious", "sleepy", "reaction"
)
/** Модели Gobkit: «сидеть» и полёта нет, зато есть бег, кусь и те же эмоции. */
private val GOB_ANIMS = setOf(
    "idle", "sleep", "walk", "run", "jump", "eat", "call", "hit", "reaction",
    "happy", "sad", "hungry", "angry", "curious", "sleepy"
)
private val DANCE_ANIMS = setOf("idle", "dance", "waltz", "lezginka", "somersault", "sleep")

private fun sanitizePetAnim(petId: String, anim: String): String {
    val allowed = when (petId) {
        in VUENA_PETS -> VUENA_ANIMS
        in LIVING_PETS -> GOB_ANIMS
        else -> DANCE_ANIMS
    }
    return anim.takeIf { it in allowed } ?: "idle"
}

/**
 * Контроллер комнаты: общая комната (меню), пять режимов, роль хост/гость,
 * WebSocket-синхронизация. Хост держит истинное состояние, гость шлёт intent.
 * Все структуры сериализуются в тот же JSON, что видит веб-клиент.
 */
class GameController(
    context: Context,
    private val store: RoomStore = RoomStore(context),
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
) {
    val scope: CoroutineScope = scope
    private val socket = RoomSocket(scope)
    val roomAccount = RoomAccountRepository(context)
    private var saveRoomJob: Job? = null

    val myNick = MutableStateFlow(store.lastNick().ifEmpty { "" })
    val myRole = MutableStateFlow(0)
    val connected = MutableStateFlow(false)
    val wsError = MutableStateFlow("")

    val shared = MutableStateFlow<SharedRoom?>(null)
    val riddle = MutableStateFlow<RiddleRoom?>(null)
    val checkers = MutableStateFlow<CheckersRoom?>(null)
    val words = MutableStateFlow<WordsRoom?>(null)
    val tod = MutableStateFlow<TodRoom?>(null)
    val watch = MutableStateFlow<WatchRoom?>(null)
    val overlay = MutableStateFlow<OverlayResult?>(null)

    var sharedKey: String = ""
    var currentKey: String = ""
    val activeModeKey: String get() = activeModeKeyRef
    private var activeModeKeyRef: String = ""

    var selectedMenuMode: Mode = Mode.Riddle
    val chosenMode = MutableStateFlow<Mode?>(null)
    val chosenPet = MutableStateFlow(store.chosenPet())
    val chosenPetAnim = MutableStateFlow(store.petAnim())
    val chosenPetOutfit = MutableStateFlow(store.petOutfit())
    val petCare = MutableStateFlow(store.petCare().decayed())
    var pendingDuration: Int = 20
    var pendingLevel: String = "easy"
    var lastLaunchedModeSeq: Int = 0
    var lastRiddleResultSeen: Int = 0
    var lastCelebratedFinishKey: String = ""

    private var tickerJob: Job? = null
    private var transitionJob: Job? = null

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 32)
    val events: SharedFlow<String> = _events

    private var petCareJob: Job? = null

    init {
        chosenMode.value = store.chosenMode()
        store.savePetCare(petCare.value)
        // Однократно переводим питомца на живую модель (Vuena) — чтобы показать уход.
        if (!store.petLivingMigrated()) {
            store.setPetLivingMigrated()
            chosenPet.value = "cat"
            store.saveChosenPet("cat")
            chosenPetAnim.value = "idle"
            store.savePetAnim("idle")
        }
        // Старые id (волк, панда, медведь и т.п.) после обновления больше не существуют —
        // переводим сохранённый выбор на живого кота.
        val fixedPet = chosenPet.value.takeIf { it in LIVING_PETS } ?: "cat"
        if (fixedPet != chosenPet.value) {
            chosenPet.value = fixedPet
            store.saveChosenPet(fixedPet)
        }
        val fixedAnim = sanitizePetAnim(chosenPet.value, chosenPetAnim.value)
        if (fixedAnim != chosenPetAnim.value) {
            chosenPetAnim.value = fixedAnim
            store.savePetAnim(fixedAnim)
        }
        // Питомец «живёт» и при открытом приложении: раз в полминуты обновляем состояние.
        petCareJob = scope.launch {
            while (true) {
                delay(30_000)
                val next = petCare.value.decayed()
                if (next != petCare.value) {
                    petCare.value = next
                    store.savePetCare(next)
                }
            }
        }
        socket.onConnected = {
            connected.value = true
            sendHello()
        }
        socket.onDisconnected = { connected.value = false }
        socket.onError = { msg ->
            wsError.value = msg
            if (msg.contains("ROOM_FULL")) {
                scope.launch {
                    delay(1200)
                    if (sharedKey.isNotEmpty() && !connected.value) {
                        socket.connect(sharedKey, myRole.value, myNick.value)
                    }
                }
            }
        }
        socket.onResync = {
            if (isHost() && connected.value) announceRoomState()
        }
        scope.launch {
            socket.messages.collect { handleMessage(it) }
        }
    }

    fun isHost(): Boolean = myRole.value != 1

    /** Выбор анимации питомца: локально + синхронизация в комнату. */
    fun choosePetAnim(anim: String) {
        val clean = anim.ifEmpty { "idle" }
        chosenPetAnim.value = clean
        store.savePetAnim(clean)
        val s = shared.value ?: return
        if (!isHost()) {
            socket.sendIntent("setPetAnim", buildJsonObject { put("anim", clean) })
            return
        }
        val arr = s.petAnims.toMutableList()
        while (arr.size < 2) arr.add(null)
        arr[0] = clean
        saveShared(s.copy(petAnims = arr))
    }

    /** Выбор наряда питомца: локально + синхронизация в комнату. */
    fun choosePetOutfit(outfit: String) {
        chosenPetOutfit.value = outfit
        store.savePetOutfit(outfit)
        val s = shared.value ?: return
        if (!isHost()) {
            socket.sendIntent("setPetOutfit", buildJsonObject { put("outfit", outfit) })
            return
        }
        val arr = s.petOutfits.toMutableList()
        while (arr.size < 2) arr.add(null)
        arr[0] = outfit
        saveShared(s.copy(petOutfits = arr))
    }

    /** Анимация, которую понимает конкретная модель: иначе сбрасываем в покой. */
    private fun sanitizeAnim(petId: String, anim: String): String = sanitizePetAnim(petId, anim)

    /** Выбор питомца игроком: сохраняем локально и отдаём в общую комнату. */
    fun choosePet(id: String) {
        val clean = id.ifEmpty { "cat" }
        chosenPet.value = clean
        store.saveChosenPet(clean)
        // Смена типа питомца может оставить анимацию, которой у новой модели нет.
        val fixed = sanitizeAnim(clean, chosenPetAnim.value)
        if (fixed != chosenPetAnim.value) choosePetAnim(fixed)
        val s = shared.value
        if (s != null) {
            val idx = if (myRole.value == 1) 1 else 0
            if (!isHost()) {
                socket.sendIntent("setPet", buildJsonObject { put("pet", clean) })
                return
            }
            val pets = s.pets.toMutableList()
            while (pets.size < 2) pets.add(null)
            pets[idx] = clean
            saveShared(s.copy(pets = pets))
        }
    }

    /** Гладкий питомца: настроение растёт, сытость чуть падает (поиграл — проголодался). */
    fun petPet() {
        val c = petCare.value
        petCare.value = c.copy(
            mood = (c.mood + 8).coerceAtMost(100),
            satiety = (c.satiety - 1).coerceAtLeast(0),
            lastSeen = System.currentTimeMillis()
        )
        store.savePetCare(petCare.value)
    }

    /** Покормить: сытость растёт, немного настроения. */
    fun petFeed() {
        val c = petCare.value
        if (c.satiety >= 100) return
        petCare.value = c.copy(
            satiety = (c.satiety + 25).coerceAtMost(100),
            mood = (c.mood + 4).coerceAtMost(100),
            lastSeen = System.currentTimeMillis()
        )
        store.savePetCare(petCare.value)
    }

    /** Уложить спать: энергия и настроение растут, сытость падает. */
    fun petSleep() {
        val c = petCare.value
        petCare.value = c.copy(
            energy = (c.energy + 30).coerceAtMost(100),
            satiety = (c.satiety - 5).coerceAtLeast(0),
            lastSeen = System.currentTimeMillis()
        )
        store.savePetCare(petCare.value)
    }

    /** Питомец наигрался: энергия падает, настроение растёт. */
    fun petPlay() {
        val c = petCare.value
        petCare.value = c.copy(
            energy = (c.energy - 12).coerceAtLeast(0),
            mood = (c.mood + 10).coerceAtMost(100),
            satiety = (c.satiety - 4).coerceAtLeast(0),
            lastSeen = System.currentTimeMillis()
        )
        store.savePetCare(petCare.value)
    }

    /** Выбор режима в лобби без запуска матча: просто фиксируем режим комнаты. */
    fun setRoomMode(mode: Mode) {
        chooseMode(mode)
        val s = shared.value ?: return
        if (!isHost()) {
            socket.sendIntent("setMode", buildJsonObject { put("mode", mode.id) })
            return
        }
        if (s.selectedMode != mode.id) {
            saveShared(s.copy(selectedMode = mode.id, modeBy = myNick.value.ifEmpty { "Игрок" }))
        }
    }

    /** Питомец игрока по его роли в комнате (для отображения в лобби). */
    suspend fun petIdForRole(role: Int): String {
        val s = shared.value ?: return chosenPet.value
        return s.pets.getOrNull(role)?.takeIf { it.isNotEmpty() } ?: chosenPet.value
    }

    fun preferredNick(fallback: String = "Игрок"): String =
        myNick.value.ifEmpty { fallback }

    fun setNick(nick: String) {
        myNick.value = nick
        store.saveLastNick(nick)
    }

    private var roleRetries = 0
    private var hostSeen = true
    private var hostSignalJob: Job? = null
    private var actingRole: Int? = null
    private fun actorRole(): Int = actingRole ?: myRole.value

    private fun actorNick(): String {
        val sharedRoom = shared.value
        // Если хост применяет намерение гостя, подпись должна быть ником гостя,
        // а не хоста (в веб-версии для этого есть actorNick()).
        val acting = actingRole
        if (acting != null && acting != myRole.value) {
            val p = sharedRoom?.players?.getOrNull(acting)
            if (!p.isNullOrEmpty()) return p
            return if (acting == 1) "Игрок 2" else "Игрок 1"
        }
        return myNick.value.ifEmpty {
            if (actorRole() == 1) (sharedRoom?.players?.getOrNull(1) ?: "Игрок 2") else "Игрок 1"
        }
    }

    // ===== подключение =====

    fun createRoom(nick: String, mode: Mode = Mode.Riddle, level: String = "easy", duration: Int = 20, launchRiddle: Boolean = false) {
        setNick(nick.ifEmpty { "Игрок 1" })
        val key = makeRoomKey()
        myRole.value = 0
        sharedKey = key
        currentKey = key
        lastLaunchedModeSeq = 0
        val room = SharedRoom(
            key = key,
            modeRoomIds = mapOf(
                "riddle" to makeDistinctRoomId("RDL"),
                "checkers" to makeDistinctRoomId("CHK"),
                "words" to makeDistinctRoomId("WRD"),
                "tod" to makeDistinctRoomId("TOD"),
                "watch" to makeDistinctRoomId("WCH")
            ),
            players = listOf(myNick.value, null),
            pets = listOf(chosenPet.value.ifEmpty { "cat" }, null),
            petAnims = listOf(chosenPetAnim.value.ifEmpty { "idle" }, null),
            petOutfits = listOf(chosenPetOutfit.value, null),
            selectedMode = if (launchRiddle) "riddle" else null,
            modeBy = if (launchRiddle) myNick.value else null,
            modeSeq = if (launchRiddle) 1 else 0,
            chat = emptyList(),
            createdAt = System.currentTimeMillis()
        )
        saveShared(room)
        if (launchRiddle) {
            val r = newRiddleRoom(key, duration, level)
            val withPlayers = r.copy(players = listOf(myNick.value, null))
            saveRiddle(withPlayers)
            riddle.value = withPlayers
            currentKey = key
            startTicker()
        }
        store.unbanRoom(key)
        connectSocket(key, 0)
        store.saveSession(key, 0, myNick.value)
        emitEvent("roomCreated:$key")
    }

    fun joinRoom(key: String, nick: String) {
        val clean = key.trim().uppercase()
        if (clean.length !in 3..20) { wsError.value = "Ключ должен быть от 3 до 20 символов"; return }
        setNick(nick.ifEmpty { "Игрок 2" })
        // Всегда закрываем прошлое соединение и даём серверу обработать
        // отключение, иначе при повторном входе в ту же комнату старый сокет
        // удаляет уже новую сессию (room.peers.delete по тому же clientId) —
        // и гость перестаёт получать состояние лобби.
        runCatching { socket.disconnect() }
        sharedKey = clean
        currentKey = clean
        lastLaunchedModeSeq = 0
        // Сбрасываем состояние прошлой комнаты, чтобы не показать чужие данные.
        shared.value = null
        riddle.value = null
        checkers.value = null
        words.value = null
        tod.value = null
        watch.value = null
        myRole.value = 1
        wsError.value = ""
        hostSeen = false
        store.unbanRoom(clean)
        hostSignalJob?.cancel()
        hostSignalJob = scope.launch {
            // Пауза, чтобы сервер успел снять старое подключение.
            delay(350)
            if (sharedKey == clean && myRole.value == 1) {
                connectSocket(clean, 1)
                store.saveSession(clean, 1, myNick.value)
            }
            delay(20000)
            if (!hostSeen && sharedKey == clean && myRole.value == 1) {
                wsError.value = "Не удалось подключиться. Проверьте ключ и что хост не вышел из комнаты."
                leaveRoom()
            }
        }
    }

    /** Гость просит хозяина заново прислать состояние лобби. */
    fun requestRoomState() {
        if (myRole.value == 1 && connected.value) sendHello()
    }

    private fun connectSocket(key: String, role: Int) {
        socket.connect(key, role, myNick.value)
    }

    /**
     * Полный обрыв сессии: отключает сокет, удаляет комнату из локального
     * хранилища и из аккаунта (roomStates), сбрасывает все режимы.
     * После выхода комната не восстанавливается.
     */
    fun endSession() {
        hostSignalJob?.cancel()
        hostSignalJob = null
        saveRoomJob?.cancel()
        saveRoomJob = null
        stopTicker()
        overlay.value = null
        checkersSelected.value = null
        checkersTargets.value = emptyList()

        val key = sharedKey.ifEmpty { currentKey }
        val s = shared.value
        if (s != null) {
            val p = s.players.toMutableList()
            while (p.size < 2) p.add(null)
            p[if (myRole.value == 1) 1 else 0] = null
            val updated = s.copy(players = p)
            shared.value = updated
            store.saveShared(updated)
            if (isHost()) {
                socket.sendState("menu", mapOf("room" to sharedToJson(updated)))
                socket.sendNav("screenHome")
            }
        }
        socket.disconnect()
        store.clearAllRoomData(s, key)
        sharedKey = ""
        currentKey = ""
        shared.value = null
        riddle.value = null
        checkers.value = null
        words.value = null
        tod.value = null
        watch.value = null
        connected.value = false
        wsError.value = ""
        selectedMenuMode = Mode.Riddle
        lastLaunchedModeSeq = 0
        lastRiddleResultSeen = 0
        activeModeKeyRef = ""
        // Жёсткий сброс: убираем вообще все локальные кэши комнат/режимов и
        // сохранённые комнаты в аккаунте, чтобы сессия не восстановилась.
        store.clearAllLocalRoomState()
        if (key.isNotEmpty()) store.banRoom(key)
        scope.launch {
            if (key.isNotEmpty()) roomAccount.deleteRoom(key)
            roomAccount.clearAllRooms()
        }
    }

    fun leaveRoom() {
        endSession()
    }

    /** Приглашение друга: подключаемся гостем к комнате хоста. */
    fun acceptInvite(roomKey: String, nick: String) {
        joinRoom(roomKey, nick.ifEmpty { myNick.value })
    }

    /** Восстановление комнаты после перезапуска с сохранением роли. */
    fun restoreSession(roomKey: String, role: Int, nick: String) {
        if (roomKey.isEmpty()) return
        setNick(nick.ifEmpty { myNick.value })
        sharedKey = roomKey
        currentKey = roomKey
        lastLaunchedModeSeq = 0
        myRole.value = if (role == 1) 1 else 0
        val cached = store.readShared(roomKey)
        if (cached != null) shared.value = cached
        connectSocket(roomKey, myRole.value)
    }

    // ===== общая комната =====

    private fun sendHello() {
        val extra = mapOf(
            "nick" to JsonPrimitive(myNick.value.ifEmpty { "Игрок" }),
            "role" to JsonPrimitive(myRole.value),
            "pet" to JsonPrimitive(chosenPet.value.ifEmpty { "cat" })
        )
        socket.sendState("hello", extra)
        if (isHost()) announceRoomState()
    }

    private fun announceRoomState() {
        val key = socket.currentKey
        if (key.isEmpty()) return
        shared.value?.let { socket.sendState("menu", mapOf("room" to sharedToJson(it))) }
        if (currentKey == key) riddle.value?.let { socket.sendState("riddle", mapOf("room" to riddleToJson(it))) }
        checkers.value?.let { socket.sendState("chk", mapOf("room" to checkersToJson(it))) }
        words.value?.let { socket.sendState("words", mapOf("room" to wordsToJson(it))) }
        tod.value?.let { socket.sendState("tod", mapOf("room" to todToJson(it))) }
        watch.value?.let { socket.sendState("watch", mapOf("room" to watchToJson(it))) }
    }

    private fun saveShared(room: SharedRoom) {
        shared.value = room
        store.saveShared(room)
        if (sharedKey.isEmpty()) sharedKey = room.key
        if (isHost()) socket.sendState("menu", mapOf("room" to sharedToJson(room)))
        // Сохраняем комнату в аккаунт (как веб-версия, с задержкой 350 мс).
        saveRoomJob?.cancel()
        saveRoomJob = scope.launch {
            delay(350)
            roomAccount.saveSharedRoom(room)
        }
    }

    private fun ensureModeId(mode: Mode): String {
        val s = shared.value
        if (s == null) return makeDistinctRoomId(mode.prefix)
        val existing = s.modeRoomIds[mode.id]
        if (!existing.isNullOrEmpty()) return existing
        val id = "${mode.prefix}-${s.key}"
        val updated = s.copy(modeRoomIds = s.modeRoomIds + (mode.id to id))
        saveShared(updated)
        return id
    }

    private fun updateShared(mutate: (SharedRoom) -> SharedRoom) {
        val s = shared.value ?: return
        saveShared(mutate(s))
    }

    fun setSharedNick(nick: String) {
        setNick(nick)
        updateShared { s ->
            val p = s.players.toMutableList()
            p[if (myRole.value == 1) 1 else 0] = nick
            s.copy(players = p)
        }
    }

    fun sendRoomChat(text: String) {
        val clean = text.trim()
        if (clean.isEmpty() || sharedKey.isEmpty()) return
        if (!isHost()) {
            socket.sendIntent("roomChat", buildJsonObject { put("text", clean) })
            return
        }
        updateShared { s ->
            s.copy(chat = s.chat + ChatLine(actorNick(), clean, System.currentTimeMillis()))
        }
    }

    // ===== навигация и выбор режима =====

    /** Режим выбран в окне выбора; сохраняется до следующего выбора. */
    fun chooseMode(mode: Mode) {
        chosenMode.value = mode
        selectedMenuMode = mode
        store.saveChosenMode(mode)
    }

    fun selectMode(mode: Mode) {
        selectedMenuMode = mode
        if (!isHost()) {
            socket.sendIntent("selectMode", buildJsonObject { put("mode", mode.id) })
            return
        }
        val s = shared.value ?: run {
            launchModeStandalone(mode)
            return
        }
        // гарантируем ID всех режимов
        var updated = s
        for (m in Mode.entries) {
            if (updated.modeRoomIds[m.id].isNullOrEmpty()) {
                updated = updated.copy(modeRoomIds = updated.modeRoomIds + (m.id to "${m.prefix}-${updated.key}"))
            }
        }
        updated = updated.copy(
            selectedMode = mode.id,
            modeBy = myNick.value.ifEmpty { "Игрок" },
            modeSeq = updated.modeSeq + 1
        )
        saveShared(updated)
        lastLaunchedModeSeq = updated.modeSeq
        launchMode(mode)
        socket.sendNav(screenForMode(mode))
        emitEvent(screenForMode(mode))
    }

    fun launchMode(mode: Mode) {
        selectedMenuMode = mode
        when (mode) {
            Mode.Riddle -> enterRiddleMode()
            Mode.Checkers -> enterCheckersMode()
            Mode.Words -> enterWordsMode()
            Mode.TruthOrDare -> enterTodMode()
            Mode.Watch -> enterWatchMode()
        }
    }

    private fun launchModeStandalone(mode: Mode) {
        val key = makeDistinctRoomId(mode.prefix)
        currentKey = key
        when (mode) {
            Mode.Checkers -> enterCheckersMode()
            Mode.Words -> enterWordsMode()
            Mode.TruthOrDare -> enterTodMode()
            Mode.Watch -> enterWatchMode()
            Mode.Riddle -> enterRiddleMode()
        }
    }

    private fun screenForMode(mode: Mode): String = when (mode) {
        Mode.Riddle -> "screenGame"
        Mode.Checkers -> "screenCheckers"
        Mode.Words -> "screenWords"
        Mode.TruthOrDare -> "screenTruthOrDare"
        Mode.Watch -> "screenWatch"
    }

    // ===== режим Загадки =====

    private fun newRiddleRoom(key: String, duration: Int, level: String): RiddleRoom {
        val picked = RiddleLogic.pickRiddle(level, emptyList(), Random.nextDouble())
        val riddleData = GameData.riddlesByLevel[level]?.get(picked.index) ?: GameData.riddlesByLevel.getValue("easy").first()
        val current = RiddleData(q = riddleData.q, a = riddleData.a, h = riddleData.h, i = picked.index)
        return RiddleRoom(
            key = key,
            level = level,
            duration = duration,
            players = listOf(null, null),
            scores = listOf(0, 0),
            turn = 0,
            round = 1,
            maxRounds = 6,
            used = listOf(picked.index),
            current = current,
            attemptsLeft = GameData.MAX_ATTEMPTS,
            endTime = System.currentTimeMillis() + duration * 1000L,
            lockedUntil = 0,
            wish = "",
            talk = emptyList(),
            answers = listOf(
                RoomMessage(nick = "ИИ", text = "[${GameData.levelLabels[level] ?: "Лёгкий"}] Загадка: ${current.q}", isAi = true)
            )
        )
    }

    fun enterRiddleMode() {
        val key = sharedKey.ifEmpty { currentKey }
        if (key.isEmpty()) return
        currentKey = key
        activeModeKeyRef = key
        var room = store.readRiddle(key)
        if (room == null && isHost()) {
            val s = shared.value
            room = newRiddleRoom(key, pendingDuration, pendingLevel).copy(
                players = s?.players?.take(2) ?: listOf(myNick.value, null)
            )
            saveRiddle(room)
        } else if (room != null && shared.value != null && isHost()) {
            val s = shared.value!!
            val p = listOf(s.players.getOrNull(0) ?: room.players.getOrNull(0), s.players.getOrNull(1) ?: room.players.getOrNull(1))
            if (p != room.players) { room = room.copy(players = p); saveRiddle(room) }
        }
        riddle.value = room
        if (!isHost()) lastRiddleResultSeen = room?.lastResult?.seq ?: 0
        if (room?.paused == true) resumeActiveGame()
        startTicker()
        emitEvent("screenGame")
    }

    private fun saveRiddle(room: RiddleRoom) {
        val stamped = room.copy(updatedAt = System.currentTimeMillis())
        riddle.value = stamped
        store.saveRiddle(stamped)
        if (isHost()) socket.sendState("riddle", mapOf("room" to riddleToJson(stamped)))
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (true) {
                delay(250)
                val room = riddle.value ?: continue
                if (!isHost()) continue
                if (room.finished || room.paused) continue
                val now = System.currentTimeMillis()
                if (room.lockedUntil != 0L && now < room.lockedUntil) continue
                if (room.endTime <= now) {
                    onTimeOut(room)
                }
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel(); tickerJob = null
        transitionJob?.cancel(); transitionJob = null
    }

    private fun onTimeOut(room: RiddleRoom) {
        val mainAnswer = room.current.a.firstOrNull() ?: "—"
        val phrase = pickFailPhrase()
        val now = System.currentTimeMillis()
        val updated = room.copy(
            lockedUntil = now + 2200,
            answers = room.answers + RoomMessage(nick = "ИИ", text = "Время вышло! $phrase. Ответ: $mainAnswer", wrong = true, isAi = true),
            resultSeq = room.resultSeq + 1,
            lastResult = RiddleResult(
                seq = room.resultSeq + 1, correct = false, answer = mainAnswer,
                duration = 2200, custom = "$phrase — ответ: $mainAnswer"
            )
        )
        saveRiddle(updated)
        overlay.value = OverlayResult(false, mainAnswer, "$phrase — ответ: $mainAnswer", room.resultSeq + 1)
        scheduleAdvance(2200, false)
    }

    private fun pickFailPhrase(): String = GameData.failPhrases[Random.nextInt(GameData.failPhrases.size)]

    private fun advanceRound(scored: Boolean) {
        if (!isHost()) return
        val room = riddle.value ?: return
        if (room.finished || room.paused) return
        var scores = room.scores.toMutableList()
        if (scored) {
            val who = room.answerRole ?: room.turn
            scores[who] = scores[who] + 1
        }
        if (room.round >= room.maxRounds) {
            val wish = buildWishText(scores, room.players)
            val done = room.copy(scores = scores, finished = true, lockedUntil = 0, wish = wish, answerRole = null)
            saveRiddle(done)
            return
        }
        val next = RiddleLogic.pickRiddle(room.level, room.used, Random.nextDouble())
        val riddleData = GameData.riddlesByLevel[room.level]?.get(next.index) ?: room.current.let { GameData.Riddle(it.q, it.a, it.h) }
        val current = RiddleData(q = riddleData.q, a = riddleData.a, h = riddleData.h, i = next.index)
        val updated = room.copy(
            scores = scores,
            round = room.round + 1,
            turn = if (room.turn == 0) 1 else 0,
            used = room.used + next.index,
            current = current,
            attemptsLeft = GameData.MAX_ATTEMPTS,
            endTime = System.currentTimeMillis() + room.duration * 1000L,
            lockedUntil = 0,
            answerRole = null,
            answers = room.answers + RoomMessage(nick = "ИИ", text = "[${GameData.levelLabels[room.level] ?: "Лёгкий"}] Загадка: ${current.q}", isAi = true)
        )
        saveRiddle(updated)
    }

    private fun buildWishText(scores: List<Int>, players: List<String?>): String {
        val s0 = scores.getOrElse(0) { 0 }
        val s1 = scores.getOrElse(1) { 0 }
        val wish = GameData.wishes[Random.nextInt(GameData.wishes.size)]
        if (s0 == s1) return "Ничья — общее желание: $wish"
        val loser = if (s0 < s1) (players.getOrNull(0) ?: "Игрок 1") else (players.getOrNull(1) ?: "Игрок 2")
        return "$loser — желание: $wish"
    }

    private fun scheduleAdvance(delayMs: Long, scored: Boolean) {
        transitionJob?.cancel()
        transitionJob = scope.launch {
            delay(delayMs)
            advanceRound(scored)
        }
    }

    fun sendTalk(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val room = riddle.value ?: return
        if (!isHost()) {
            socket.sendIntent("riddleTalk", buildJsonObject { put("text", clean) })
            return
        }
        saveRiddle(room.copy(talk = room.talk + ChatLine(actorNick(), clean, System.currentTimeMillis())))
    }

    fun sendRiddleAnswer(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val room = riddle.value ?: return
        if (room.finished) return
        if (!isHost()) {
            socket.sendIntent("riddleAnswer", buildJsonObject { put("text", clean) })
            return
        }
        val now = System.currentTimeMillis()
        if (room.lockedUntil != 0L && now < room.lockedUntil) return
        if (room.turn != actorRole()) return
        val matched = RiddleLogic.isCorrectAnswer(clean, room.current.a)
        val mainAnswer = room.current.a.firstOrNull() ?: "—"
        val answers = room.answers + RoomMessage(nick = actorNick(), text = clean, match = matched, wrong = !matched)
        if (matched) {
            val updated = room.copy(
                answers = answers,
                lockedUntil = now + 2200,
                answerRole = actorRole(),
                resultSeq = room.resultSeq + 1,
                lastResult = RiddleResult(room.resultSeq + 1, true, mainAnswer, 2200, "")
            )
            saveRiddle(updated)
            overlay.value = OverlayResult(true, mainAnswer, "", updated.lastResult!!.seq)
            lastCelebratedFinishKey = ""
            scheduleAdvance(2200, true)
        } else {
            val nextAttempts = maxOf(0, room.attemptsLeft - 1)
            if (nextAttempts <= 0) {
                val phrase = pickFailPhrase()
                val updated = room.copy(
                    answers = answers + RoomMessage(nick = "ИИ", text = "$phrase. Ответ: $mainAnswer", wrong = true, isAi = true),
                    attemptsLeft = 0,
                    lockedUntil = now + 2200,
                    resultSeq = room.resultSeq + 1,
                    lastResult = RiddleResult(room.resultSeq + 1, false, mainAnswer, 2200, "$phrase — ответ: $mainAnswer")
                )
                saveRiddle(updated)
                overlay.value = OverlayResult(false, mainAnswer, "$phrase — ответ: $mainAnswer", updated.lastResult!!.seq)
                scheduleAdvance(2200, false)
            } else {
                val updated = room.copy(
                    answers = answers,
                    attemptsLeft = nextAttempts,
                    resultSeq = room.resultSeq + 1,
                    lastResult = RiddleResult(room.resultSeq + 1, false, mainAnswer, 1100, "", flashOnly = true)
                )
                saveRiddle(updated)
            }
        }
    }

    fun riddleHostOk() {
        if (!isHost()) { socket.sendIntent("riddleOk"); return }
        val room = riddle.value ?: return
        if (room.finished) return
        val mainAnswer = room.current.a.firstOrNull() ?: "—"
        val now = System.currentTimeMillis()
        val updated = room.copy(
            answerRole = room.turn,
            lockedUntil = now + 2200,
            resultSeq = room.resultSeq + 1,
            lastResult = RiddleResult(room.resultSeq + 1, true, mainAnswer, 2200, "")
        )
        saveRiddle(updated)
        overlay.value = OverlayResult(true, mainAnswer, "", updated.lastResult!!.seq)
        scheduleAdvance(2200, true)
    }

    fun riddleHostFail() {
        if (!isHost()) { socket.sendIntent("riddleFail"); return }
        val room = riddle.value ?: return
        if (room.finished) return
        val mainAnswer = room.current.a.firstOrNull() ?: "—"
        val phrase = pickFailPhrase()
        val updated = room.copy(
            answers = room.answers + RoomMessage(nick = "ИИ", text = "$phrase. Ответ: $mainAnswer", wrong = true, isAi = true),
            attemptsLeft = 0,
            resultSeq = room.resultSeq + 1,
            lastResult = RiddleResult(room.resultSeq + 1, false, mainAnswer, 2000, "$phrase — ответ: $mainAnswer")
        )
        saveRiddle(updated)
        overlay.value = OverlayResult(false, mainAnswer, "$phrase — ответ: $mainAnswer", updated.lastResult!!.seq)
        advanceRound(false)
    }

    fun riddleHostNew() {
        if (!isHost()) { socket.sendIntent("riddleNew"); return }
        val room = riddle.value ?: return
        if (room.finished) return
        val next = RiddleLogic.pickRiddle(room.level, room.used, Random.nextDouble())
        val data = GameData.riddlesByLevel[room.level]?.get(next.index) ?: return
        val current = RiddleData(q = data.q, a = data.a, h = data.h, i = next.index)
        val updated = room.copy(
            used = room.used + next.index,
            current = current,
            attemptsLeft = GameData.MAX_ATTEMPTS,
            endTime = System.currentTimeMillis() + room.duration * 1000L,
            lockedUntil = 0,
            answers = room.answers + RoomMessage(nick = "ИИ", text = "[${GameData.levelLabels[room.level] ?: "Лёгкий"}] Загадка: ${current.q}", isAi = true)
        )
        saveRiddle(updated)
    }

    fun riddleRematch() {
        if (!isHost()) { socket.sendIntent("riddleRematch"); return }
        val room = riddle.value ?: return
        val fresh = newRiddleRoom(room.key, room.duration, room.level).copy(
            players = room.players,
            talk = room.talk
        )
        lastCelebratedFinishKey = ""
        overlay.value = null
        saveRiddle(fresh)
    }

    fun pauseActiveGame() {
        val room = riddle.value ?: return
        if (room.finished || room.paused) return
        val left = maxOf(1, ((room.endTime - System.currentTimeMillis()) / 1000.0).toInt())
        saveRiddle(room.copy(paused = true, pausedLeft = left, pausedAt = System.currentTimeMillis()))
    }

    fun resumeActiveGame() {
        val room = riddle.value ?: return
        if (!room.paused) return
        val left = room.pausedLeft ?: room.duration
        saveRiddle(room.copy(
            endTime = System.currentTimeMillis() + left * 1000L,
            paused = false
        ))
    }

    // ===== режим Шашки =====

    private fun newCheckersRoom(key: String, players: List<String?>): CheckersRoom {
        val board = CheckersLogic.createInitialBoard()
        return CheckersRoom(
            key = key,
            players = players,
            board = board.map { row -> row.map { p -> p?.let { Piece(it.color, it.king) } } },
            turn = "w",
            chat = emptyList()
        )
    }

    fun enterCheckersMode() {
        // В веб-версии комната шашек использует общий ключ комнаты (currentKey),
        // а не отдельный CHK-идентификатор — иначе веб-хост и нативный гость
        // оказались бы в разных комнатах.
        val key = currentKey.ifEmpty { sharedKey }.ifEmpty { ensureModeId(Mode.Checkers) }
        currentKey = key
        activeModeKeyRef = key
        var room = store.readCheckers(key)
        if (room == null && isHost()) {
            room = newCheckersRoom(key, shared.value?.players?.take(2) ?: listOf(myNick.value, null))
            saveCheckers(room)
        } else if (room != null && isHost()) {
            val p = shared.value?.players?.take(2)
            if (p != null) { room = room.copy(players = p); saveCheckers(room) }
        }
        checkers.value = room
        if (room != null && !isHost()) {
            val mySide = if (myRole.value == 1) "b" else "w"
            val locked = room.lockedCaptureFrom
            if (locked != null && room.turn == mySide) {
                val board = toLogicBoard(room)
                val cont = CheckersLogic.findCapturesForPiece(board, locked[0], locked[1])
                if (cont.isNotEmpty()) {
                    checkersSelected.value = listOf(locked[0], locked[1])
                    checkersTargets.value = cont.map { listOf(it.to.r, it.to.c) }
                }
            }
        }
        emitEvent("screenCheckers")
    }

    private fun saveCheckers(room: CheckersRoom) {
        val stamped = room.copy(seq = room.seq + 1, updatedAt = System.currentTimeMillis())
        checkers.value = stamped
        store.saveCheckers(stamped)
        if (isHost()) socket.sendState("chk", mapOf("room" to checkersToJson(stamped)))
    }

    /** Клик по клетке. Гость выбирает ход локально и шлёт готовый ход хосту. */
    fun onCheckersClick(r: Int, c: Int) {
        val room = checkers.value ?: return
        if (room.finished) return
        val mySide = if (myRole.value == 1) "b" else "w"
        if (room.turn != mySide) return
        val board = toLogicBoard(room)
        val legal = CheckersLogic.getLegalMovesForColor(board, room.turn, room.lockedCaptureFrom?.let { CheckersLogic.Cell(it[0], it[1]) })
        val selected = checkersSelected.value
        if (selected != null) {
            val chosen = legal.firstOrNull { it.from.r == selected[0] && it.from.c == selected[1] && it.to.r == r && it.to.c == c }
            if (chosen != null) {
                checkersSelected.value = null
                checkersTargets.value = emptyList()
                if (!isHost()) {
                    socket.sendIntent("chkMove", buildJsonObject {
                        put("r", r); put("c", c)
                        put("from", buildJsonArray { add(JsonPrimitive(selected[0])); add(JsonPrimitive(selected[1])) })
                    })
                    return
                }
                hostCheckersMove(r, c, selected)
                return
            }
        }
        val clicked = room.board.getOrNull(r)?.getOrNull(c)
        if (clicked != null && clicked.color == mySide) {
            val moves = legal.filter { it.from.r == r && it.from.c == c }
            if (moves.isNotEmpty()) {
                checkersSelected.value = listOf(r, c)
                checkersTargets.value = moves.map { listOf(it.to.r, it.to.c) }
            } else {
                checkersSelected.value = null
                checkersTargets.value = emptyList()
            }
        } else {
            checkersSelected.value = null
            checkersTargets.value = emptyList()
        }
    }

    val checkersSelected = MutableStateFlow<List<Int>?>(null)
    val checkersTargets = MutableStateFlow<List<List<Int>>>(emptyList())

    fun hostCheckersMove(r: Int, c: Int, fromOverride: List<Int>? = null) {
        if (!isHost()) return
        val room = checkers.value ?: return
        if (room.finished) return
        val mySide = if (actorRole() == 1) "b" else "w"
        if (room.turn != mySide) return
        val board = toLogicBoard(room)
        val legal = CheckersLogic.getLegalMovesForColor(board, room.turn, room.lockedCaptureFrom?.let { CheckersLogic.Cell(it[0], it[1]) })
        val from = fromOverride ?: checkersSelected.value
        val chosen = from?.let { f -> legal.firstOrNull { it.from.r == f[0] && it.from.c == f[1] && it.to.r == r && it.to.c == c } }
        if (chosen != null) {
            val res = CheckersLogic.applyMove(board, chosen, room.lockedCaptureFrom?.let { CheckersLogic.Cell(it[0], it[1]) })
            val promoted = chosen.captures.isNotEmpty() || true
            var updated = room.copy(
                board = res.board.map { row -> row.map { p -> p?.let { Piece(it.color, it.king) } } },
                capturedWhite = room.capturedWhite + res.capturedWhite,
                capturedBlack = room.capturedBlack + res.capturedBlack
            )
            if (res.lockedCaptureFrom != null) {
                updated = updated.copy(lockedCaptureFrom = listOf(res.lockedCaptureFrom.r, res.lockedCaptureFrom.c))
                if (actorRole() == myRole.value) {
                    checkersSelected.value = listOf(res.lockedCaptureFrom.r, res.lockedCaptureFrom.c)
                    checkersTargets.value = CheckersLogic.findCapturesForPiece(res.board, res.lockedCaptureFrom.r, res.lockedCaptureFrom.c)
                        .map { listOf(it.to.r, it.to.c) }
                } else {
                    checkersSelected.value = null
                    checkersTargets.value = emptyList()
                }
            } else {
                updated = updated.copy(lockedCaptureFrom = null, turn = if (room.turn == "w") "b" else "w")
                checkersSelected.value = null
                checkersTargets.value = emptyList()
                val winner = CheckersLogic.checkWinner(res.board, updated.turn)
                if (winner != null) {
                    updated = updated.copy(finished = true, winner = winner.color, reason = winner.reason)
                }
            }
            saveCheckers(updated)
            return
        }
        if (actorRole() != myRole.value) return
        val clicked = room.board.getOrNull(r)?.getOrNull(c)
        if (clicked != null && clicked.color == mySide) {
            val moves = legal.filter { it.from.r == r && it.from.c == c }
            if (moves.isNotEmpty()) {
                checkersSelected.value = listOf(r, c)
                checkersTargets.value = moves.map { listOf(it.to.r, it.to.c) }
            }
        }
    }

    fun checkersBoardFor(r: CheckersRoom): CheckersBoard = toLogicBoard(r)

    fun resetCheckers() {
        val room = checkers.value ?: return
        if (!isHost()) { socket.sendIntent("chkReset"); return }
        checkersSelected.value = null
        checkersTargets.value = emptyList()
        val fresh = newCheckersRoom(room.key, room.players)
        saveCheckers(fresh)
    }

    fun sendCheckersChat(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val room = checkers.value ?: return
        if (!isHost()) { socket.sendIntent("chkChat", buildJsonObject { put("text", clean) }); return }
        saveCheckers(room.copy(chat = room.chat + ChatLine(actorNick(), clean, System.currentTimeMillis())))
    }

    private fun toLogicBoard(room: CheckersRoom): CheckersBoard {
        return Array(8) { r ->
            Array(8) { c ->
                room.board.getOrNull(r)?.getOrNull(c)?.let { CheckersLogic.Piece(it.color, it.king) }
            }
        }
    }

    // ===== режим Слова =====

    private fun newWordsRoom(key: String, players: List<String?>): WordsRoom = WordsRoom(
        key = key,
        players = players,
        scores = listOf(0, 0),
        turn = 0,
        usedWords = emptyList(),
        messages = listOf(RoomMessage(kind = "sys", nick = "Система", text = "Режим «Слова» запущен! Можно: города, машины, имена, названия, страны."))
    )

    fun enterWordsMode() {
        val key = ensureModeId(Mode.Words)
        activeModeKeyRef = key
        var room = store.readWords(key)
        if (room == null && isHost()) {
            room = newWordsRoom(key, shared.value?.players?.take(2) ?: listOf(myNick.value, null))
            saveWords(room)
        } else if (room != null && isHost()) {
            val p = shared.value?.players?.take(2)
            if (p != null && p != room.players) { room = room.copy(players = p); saveWords(room) }
        }
        words.value = room
        emitEvent("screenWords")
    }

    private fun saveWords(room: WordsRoom) {
        val stamped = room.copy(seq = room.seq + 1, updatedAt = System.currentTimeMillis())
        words.value = stamped
        store.saveWords(stamped)
        if (isHost()) socket.sendState("words", mapOf("room" to wordsToJson(stamped)))
    }

    fun sendWord(raw: String) {
        val clean = raw.trim()
        if (clean.isEmpty()) return
        val room = words.value ?: return
        if (!isHost()) {
            socket.sendIntent("wordsSend", buildJsonObject { put("text", clean) })
            return
        }
        if (actorRole() != room.turn) return
        val verdict = WordsLogic.validate(clean, room.usedWords)
        if (verdict != WordsLogic.Verdict.OK) {
            val reason = WordsLogic.reasonText(verdict, clean, room.usedWords)
            val alert = WordsAlert(seq = room.seq + 1, text = "$reason — экран мигает красным и вибрирует!")
            saveWords(room.copy(
                messages = room.messages + RoomMessage(kind = "bad", nick = actorNick(), text = "$clean — $reason"),
                lastAlert = alert
            ))
            emitEvent("wordsAlert:$reason")
            return
        }
        val scores = room.scores.toMutableList()
        scores[room.turn] = scores[room.turn] + 1
        saveWords(room.copy(
            usedWords = room.usedWords + clean,
            scores = scores,
            turn = if (room.turn == 0) 1 else 0,
            messages = room.messages + RoomMessage(kind = "ok", nick = actorNick(), text = clean)
        ))
    }

    fun resetWords() {
        val room = words.value ?: return
        if (!isHost()) { socket.sendIntent("wordsReset"); return }
        saveWords(newWordsRoom(room.key, room.players))
    }

    // ===== режим Правда или действие =====

    private fun newTodRoom(key: String, players: List<String?>): TodRoom = TodRoom(
        key = key,
        players = players.map { it ?: "" }.let { if (it.size < 2) it + "" else it },
        phase = "idle",
        messages = listOf(RoomMessage(kind = "sys", nick = "Система", text = "Комната «Правда или действие» готова. Общайтесь, пишите РП (/me ...) и крутите бутылку!"))
    )

    fun enterTodMode() {
        val key = ensureModeId(Mode.TruthOrDare)
        activeModeKeyRef = key
        var room = store.readTod(key)
        if (room == null && isHost()) {
            val p = shared.value?.players?.take(2) ?: listOf(myNick.value, "Игрок 2")
            room = newTodRoom(key, p).copy(players = p.map { it ?: "" }.let { if (it.size < 2) it + "" else it })
            saveTod(room)
        } else if (room != null && isHost()) {
            val p = shared.value?.players?.take(2)
            if (p != null) {
                val mapped = p.map { it ?: "" }.let { if (it.size < 2) it + "" else it }
                if (mapped != room.players) { room = room.copy(players = mapped); saveTod(room) }
            }
        }
        tod.value = room
        emitEvent("screenTruthOrDare")
    }

    private fun saveTod(room: TodRoom) {
        val stamped = room.copy(seq = room.seq + 1, updatedAt = System.currentTimeMillis())
        tod.value = stamped
        store.saveTod(stamped)
        if (isHost()) socket.sendState("tod", mapOf("room" to todToJson(stamped)))
    }

    fun todSpin() {
        if (!isHost()) { socket.sendIntent("todSpin"); return }
        val room = tod.value ?: return
        val target = TodLogic.pickBottleTarget(Random.nextDouble())
        val extraTurns = 360 * (4 + Random.nextInt(3))
        val targetAngle = when (target) { 0 -> 0; 1 -> 180; else -> 90 }
        val baseMod = ((room.bottleAngle % 360) + 360) % 360
        val delta = ((targetAngle - baseMod) + 360) % 360
        val updated = room.copy(
            bottleAngle = room.bottleAngle + extraTurns + delta,
            spinSeq = room.spinSeq + 1,
            targetRole = target,
            choice = null,
            taskText = "",
            phase = "spinning"
        )
        saveTod(updated)
        scope.launch {
            delay(2300)
            val cur = tod.value ?: return@launch
            if (cur.spinSeq != updated.spinSeq) return@launch
            if (cur.targetRole == null) {
                saveTod(cur.copy(phase = "idle", messages = cur.messages + RoomMessage(kind = "sys", nick = "Бутылка", text = "Бутылка ни на кого не указала — крутите ещё раз!")))
            } else {
                val tName = cur.players.getOrNull(cur.targetRole) ?: "Игрок ${cur.targetRole + 1}"
                saveTod(cur.copy(phase = "choosing", messages = cur.messages + RoomMessage(kind = "sys", nick = "Бутылка", text = "Бутылка указала на $tName!")))
            }
        }
    }

    fun todPick(choice: String) {
        if (!isHost()) {
            socket.sendIntent(if (choice == "truth") "todPickTruth" else "todPickDare")
            return
        }
        val room = tod.value ?: return
        if (room.phase != "choosing") return
        if (actorRole() != room.targetRole) return
        saveTod(room.copy(choice = choice, phase = "proposing"))
    }

    fun todProposal(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        if (!isHost()) { socket.sendIntent("todProposal", buildJsonObject { put("text", clean) }); return }
        val room = tod.value ?: return
        if (room.phase != "proposing") return
        val askerRole = if (room.targetRole == 0) 1 else 0
        if (actorRole() != askerRole) return
        val target = room.targetRole ?: return
        val askerName = room.players.getOrNull(askerRole)?.ifEmpty { null } ?: "Игрок ${askerRole + 1}"
        val targetName = room.players.getOrNull(target)?.ifEmpty { null } ?: "Игрок ${target + 1}"
        val prefix = if (room.choice == "truth") "[Правда] " else "[Действие] "
        saveTod(room.copy(
            taskText = clean,
            phase = "active",
            messages = room.messages + RoomMessage(kind = "sys", nick = "$askerName → $targetName", text = prefix + clean)
        ))
    }

    fun todComplete() {
        if (!isHost()) { socket.sendIntent("todComplete"); return }
        val room = tod.value ?: return
        saveTod(room.copy(
            phase = "idle", targetRole = null, choice = null, taskText = "",
            messages = room.messages + RoomMessage(kind = "sys", nick = "Система", text = "Задание выполнено! Можно крутить бутылку дальше.")
        ))
    }

    fun todReset() {
        if (!isHost()) { socket.sendIntent("todReset"); return }
        val room = tod.value ?: return
        val fresh = newTodRoom(room.key, room.players.map { it })
        saveTod(fresh.copy(messages = room.messages))
    }

    fun sendTodChat(raw: String, forceRp: Boolean = false) {
        val clean = raw.trim()
        if (clean.isEmpty()) return
        val room = tod.value ?: return
        if (!isHost()) {
            socket.sendIntent(if (forceRp) "todRp" else "todChat", buildJsonObject { put("text", clean) })
            return
        }
        val isRp = forceRp || TodLogic.isRpMessage(clean)
        val text = if (forceRp) TodLogic.forceRpText(clean) else TodLogic.formatRpText(clean)
        saveTod(room.copy(messages = room.messages + RoomMessage(kind = if (isRp) "rp" else "chat", nick = actorNick(), text = text)))
    }

    // ===== режим Смотреть вместе =====

    private fun newWatchRoom(key: String, players: List<String?>): WatchRoom = WatchRoom(
        key = key,
        players = players,
        url = "",
        kind = "",
        time = 0.0,
        playing = false,
        rate = 1.0,
        messages = listOf(RoomMessage(kind = "sys", nick = "Система", text = "Вставьте ссылку на видео — смотреть будем синхронно."))
    )

    fun enterWatchMode() {
        val key = ensureModeId(Mode.Watch)
        activeModeKeyRef = key
        var room = store.readWatch(key)
        if (room == null && isHost()) {
            room = newWatchRoom(key, shared.value?.players?.take(2) ?: listOf(myNick.value, null))
            saveWatch(room)
        } else if (room != null && isHost()) {
            val p = shared.value?.players?.take(2)
            if (p != null && p != room.players) { room = room.copy(players = p); saveWatch(room) }
        }
        watch.value = room
        emitEvent("screenWatch")
    }

    private fun saveWatch(room: WatchRoom) {
        val stamped = room.copy(seq = room.seq + 1, updatedAt = System.currentTimeMillis())
        watch.value = stamped
        store.saveWatch(stamped)
        if (isHost()) socket.sendState("watch", mapOf("room" to watchToJson(stamped)))
    }

    fun watchSetUrl(raw: String) {
        val url = raw.trim()
        if (url.isEmpty()) { wsError.value = "Вставьте ссылку"; return }
        val parsed = WatchLogic.parseUrl(url)
        if (parsed == null) { wsError.value = "Не удалось разобрать ссылку"; return }
        if (!isHost()) { socket.sendIntent("watchUrl", buildJsonObject { put("url", url) }); return }
        val room = watch.value ?: return
        val kind = if (parsed is WatchLogic.Media.YouTube) "yt" else "vid"
        saveWatch(room.copy(
            url = url, kind = kind, time = 0.0, playing = true,
            messages = room.messages + RoomMessage(kind = "sys", nick = "Система", text = "Видео загружено: ${url.take(80)}")
        ))
    }

    fun watchAction(patch: WatchPatch) {
        if (!isHost()) {
            val data = buildJsonObject {
                if (patch.playing != null) put("playing", patch.playing)
                if (patch.time != null) put("time", patch.time)
                if (patch.updatedAt != null) put("updatedAt", patch.updatedAt)
            }
            socket.sendIntent("watchAction", buildJsonObject { put("patch", data) })
            return
        }
        val room = watch.value ?: return
        val updated = room.copy(
            playing = patch.playing ?: room.playing,
            time = patch.time ?: room.time,
            updatedAt = patch.updatedAt ?: System.currentTimeMillis()
        )
        saveWatch(updated)
    }

    fun watchSendChat(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val room = watch.value ?: return
        if (!isHost()) { socket.sendIntent("watchChat", buildJsonObject { put("text", clean) }); return }
        saveWatch(room.copy(messages = room.messages + RoomMessage(kind = "chat", nick = actorNick(), text = clean)))
    }

    data class WatchPatch(val playing: Boolean? = null, val time: Double? = null, val updatedAt: Long? = null)

    // ===== обработка сообщений сокета =====

    private fun handleMessage(msg: RoomSocket.Incoming) {
        val payload = msg.payload
        val kind = payload.str("kind")
        when (msg.type) {
            "join" -> handleJoin(msg)
            "error" -> wsError.value = payload.str("message", "Ошибка комнаты")
        }
        if (msg.type != "state" && msg.type != "action") return
        when (kind) {
            "hello" -> if (isHost()) announceRoomState()
            "leave" -> handleLeave(msg)
            "intent" -> if (isHost()) applyGuestIntent(payload.str("action"), payload.objOrNull("data") ?: JsonObject(emptyMap()))
            "nav" -> if (!isHost()) {
                val navTarget = payload.str("screen")
                if (navTarget == "screenMenu") {
                    // Хозяин вернулся в лобби — гость тоже возвращается в то же лобби.
                    emitEvent("screenMenu")
                } else if (navTarget == "screenHome") {
                    // Хозяин полностью вышел из комнаты — гость тоже выходит.
                    endSession()
                    emitEvent("screenHome")
                } else {
                    emitEvent("authNav:" + navTarget)
                }
            }
            "menu" -> payload.objOrNull("room")?.let { applyRemoteShared(it) }
            "riddle" -> payload.objOrNull("room")?.let { applyRemoteRiddle(it) }
            "chk" -> payload.objOrNull("room")?.let { applyRemoteCheckers(it) }
            "words" -> payload.objOrNull("room")?.let { applyRemoteWords(it) }
            "tod" -> payload.objOrNull("room")?.let { applyRemoteTod(it) }
            "watch" -> payload.objOrNull("room")?.let { applyRemoteWatch(it) }
        }
    }

    private fun handleJoin(msg: RoomSocket.Incoming) {
        val payload = msg.payload
        if (msg.senderId == "server") {
            val assigned = payload["assignedRole"]?.let { (it as? JsonPrimitive)?.content?.toIntOrNull() }
            if (assigned != null && assigned != myRole.value) {
                // Сервер мог ещё держать наш старый слот и выдать противоположную роль.
                // Просим нужную роль повторно, как веб-версия.
                if (roleRetries < 5) {
                    roleRetries++
                    val wanted = myRole.value
                    val key = sharedKey
                    scope.launch {
                        delay(900L * roleRetries)
                        if (key.isNotEmpty() && sharedKey == key && myRole.value == wanted) {
                            socket.connect(key, wanted, myNick.value)
                        }
                    }
                    return
                }
                myRole.value = assigned
            }
            roleRetries = 0
            val players = payload["players"]
            if (players is JsonArray) {
                val fresh = MutableList<String?>(2) { null }
                for (p in players) {
                    if (p is JsonObject) {
                        val role = p.int("role")
                        val nick = p.str("nick")
                        if (nick.isNotEmpty()) fresh[if (role == 1) 1 else 0] = nick
                    }
                }
                val s = shared.value
                if (s != null) saveShared(s.copy(players = fresh))
            }
            if (isHost()) {
                syncPlayersToRooms()
                announceRoomState()
            }
            // проверим, не пора ли гостю запустить режим
            maybeLaunchFromShared()
        } else {
            val nick = payload.str("nick")
            val role = payload["role"]?.let { (it as? JsonPrimitive)?.content?.toIntOrNull() } ?: if (msg.senderId.isEmpty()) 1 else 1
            val s = shared.value
            if (s != null && nick.isNotEmpty()) {
                val fresh = s.players.toMutableList()
                while (fresh.size < 2) fresh.add(null)
                fresh[if (role == 1) 1 else 0] = nick
                val petFresh = s.pets.toMutableList()
                while (petFresh.size < 2) petFresh.add(null)
                val petId = payload.str("pet")
                if (petId.isNotEmpty()) petFresh[if (role == 1) 1 else 0] = petId
                saveShared(s.copy(players = fresh, pets = petFresh))
            }
            if (isHost()) {
                syncPlayersToRooms()
                announceRoomState()
            }
        }
    }

    private fun handleLeave(msg: RoomSocket.Incoming) {
        val payload = msg.payload
        val leftRole = payload["role"]?.let { (it as? JsonPrimitive)?.content?.toIntOrNull() }
        val s = shared.value
        if (s != null) {
            val fresh = s.players.toMutableList()
            if (leftRole != null && leftRole in 0..1) fresh[leftRole] = null
            saveShared(s.copy(players = fresh))
        }
        if (leftRole != null && leftRole != myRole.value) {
            pauseActiveGame()
        }
        if (isHost()) syncPlayersToRooms()
    }

    fun syncPlayersToRooms() {
        val s = shared.value ?: return
        if (!isHost()) return
        val p = s.players
        riddle.value?.let { r ->
            val np = listOf(p.getOrNull(0) ?: r.players.getOrNull(0), p.getOrNull(1) ?: r.players.getOrNull(1))
            if (np != r.players) saveRiddle(r.copy(players = np))
        }
        checkers.value?.let { r ->
            if (p != r.players) saveCheckers(r.copy(players = p))
        }
        words.value?.let { r ->
            if (p != r.players) saveWords(r.copy(players = p))
        }
        tod.value?.let { r ->
            val np = p.map { it ?: "" }.let { if (it.size < 2) it + "" else it }
            if (np != r.players) saveTod(r.copy(players = np))
        }
        watch.value?.let { r ->
            if (p != r.players) saveWatch(r.copy(players = p))
        }
    }

    private fun applyRemoteShared(obj: JsonObject) {
        val room = decodeShared(obj) ?: return
        hostSeen = true
        hostSignalJob?.cancel()
        val prev = shared.value
        val merged = if (prev != null && prev.key == room.key) {
            room.copy(modeRoomIds = prev.modeRoomIds + room.modeRoomIds)
        } else room
        shared.value = merged
        store.saveShared(merged)
        if (sharedKey.isEmpty()) sharedKey = merged.key
        if (isHost()) return
        syncPlayersToRooms()
        maybeLaunchFromShared()
    }

    private fun maybeLaunchFromShared() {
        val s = shared.value ?: return
        if (s.modeSeq > lastLaunchedModeSeq && s.selectedMode != null) {
            lastLaunchedModeSeq = s.modeSeq
            val mode = Mode.entries.firstOrNull { it.id == s.selectedMode } ?: return
            launchMode(mode)
            emitEvent(screenForMode(mode))
        }
    }

    private fun applyRemoteRiddle(obj: JsonObject) {
        val room = runCatching { DuoJson.decodeFromString<RiddleRoom>(obj.toString()) }.getOrNull() ?: return
        val merged = room.copy(players = mergePlayers(riddle.value?.players, room.players))
        riddle.value = merged
        store.saveRiddle(merged)
        if (!isHost()) {
            val lr = merged.lastResult
            if (lr != null && lr.seq != lastRiddleResultSeen) {
                lastRiddleResultSeen = lr.seq
                if (!lr.flashOnly) {
                    overlay.value = OverlayResult(lr.correct, lr.answer, lr.custom, lr.seq)
                }
            }
        }
    }

    private fun applyRemoteCheckers(obj: JsonObject) {
        val room = runCatching { DuoJson.decodeFromString<CheckersRoom>(obj.toString()) }.getOrNull() ?: return
        val merged = room.copy(players = mergePlayers(checkers.value?.players, room.players))
        checkers.value = merged
        store.saveCheckers(merged)
        // Гость после серии взятий восстанавливает выделение захваченной шашки.
        if (!isHost()) {
            val mySide = if (myRole.value == 1) "b" else "w"
            val locked = merged.lockedCaptureFrom
            if (locked != null && merged.turn == mySide) {
                val board = toLogicBoard(merged)
                val cont = CheckersLogic.findCapturesForPiece(board, locked[0], locked[1])
                if (cont.isNotEmpty()) {
                    checkersSelected.value = listOf(locked[0], locked[1])
                    checkersTargets.value = cont.map { listOf(it.to.r, it.to.c) }
                }
            }
        }
    }

    private fun applyRemoteWords(obj: JsonObject) {
        val room = runCatching { DuoJson.decodeFromString<WordsRoom>(obj.toString()) }.getOrNull() ?: return
        val merged = room.copy(players = mergePlayers(words.value?.players, room.players))
        words.value = merged
        store.saveWords(merged)
    }

    private fun applyRemoteTod(obj: JsonObject) {
        val room = runCatching { DuoJson.decodeFromString<TodRoom>(obj.toString()) }.getOrNull() ?: return
        tod.value = room
        store.saveTod(room)
    }

    private fun applyRemoteWatch(obj: JsonObject) {
        val room = runCatching { DuoJson.decodeFromString<WatchRoom>(obj.toString()) }.getOrNull() ?: return
        val merged = room.copy(players = mergePlayers(watch.value?.players, room.players))
        watch.value = merged
        store.saveWatch(merged)
    }

    private fun mergePlayers(local: List<String?>?, remote: List<String?>): List<String?> {
        val out = (0..1).map { i -> remote.getOrNull(i)?.takeIf { it.isNotEmpty() } ?: local?.getOrNull(i) }
        return out
    }

    private fun decodeShared(obj: JsonObject): SharedRoom? {
        return runCatching { DuoJson.decodeFromString<SharedRoom>(obj.toString()) }.getOrNull()
    }

    private fun applyGuestIntent(action: String, data: JsonObject) {
        var pendingEndSession = false
        var pendingReturnLobby = false
        val prevRole = myRole.value
        val prevActing = actingRole
        // Намерение пришло от гостя: хост применяет его у себя как хост,
        // но все проверки роли и подписи должны видеть гостя.
        try {
            myRole.value = 0
            actingRole = 1
            when (action) {
                "riddleTalk" -> sendTalk(data.str("text"))
                "riddleAnswer" -> sendRiddleAnswer(data.str("text"))
                "riddleOk" -> riddleHostOk()
                "riddleFail" -> riddleHostFail()
                "riddleNew" -> riddleHostNew()
                "riddleSettings" -> riddleSetSettings(
                    level = data.str("level").ifEmpty { null },
                    duration = data.int("duration").takeIf { it > 0 }
                )
                "riddleRematch" -> riddleRematch()
                "selectMode" -> selectMode(Mode.entries.firstOrNull { it.id == data.str("mode") } ?: Mode.Riddle)
                "setMode" -> {
                    val m = Mode.entries.firstOrNull { it.id == data.str("mode") }
                    if (m != null) {
                        val s = shared.value
                        if (s != null && s.selectedMode != m.id) {
                            saveShared(s.copy(selectedMode = m.id, modeBy = actorNick()))
                        }
                    }
                }
                "setPet" -> {
                    val s = shared.value
                    if (s != null) {
                        val id = data.str("pet").ifEmpty { "cat" }
                        val pets = s.pets.toMutableList()
                        while (pets.size < 2) pets.add(null)
                        pets[1] = id
                        saveShared(s.copy(pets = pets))
                    }
                }
                "setPetAnim" -> {
                    val s = shared.value
                    if (s != null) {
                        val arr = s.petAnims.toMutableList()
                        while (arr.size < 2) arr.add(null)
                        arr[1] = data.str("anim").ifEmpty { "idle" }
                        saveShared(s.copy(petAnims = arr))
                    }
                }
                "setPetOutfit" -> {
                    val s = shared.value
                    if (s != null) {
                        val arr = s.petOutfits.toMutableList()
                        while (arr.size < 2) arr.add(null)
                        arr[1] = data.str("outfit")
                        saveShared(s.copy(petOutfits = arr))
                    }
                }
                "leaveToMenu" -> {
                    // Гость вышел из режима: хост возвращается в то же лобби.
                    pendingReturnLobby = true
                }
                "chkMove" -> {
                    val from = (data["from"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content?.toIntOrNull() }
                    hostCheckersMove(data.int("r"), data.int("c"), from)
                }
                "chkReset" -> resetCheckers()
                "chkChat" -> sendCheckersChat(data.str("text"))
                "wordsSend" -> sendWord(data.str("text"))
                "wordsReset" -> resetWords()
                "todSpin" -> todSpin()
                "todPickTruth" -> todPick("truth")
                "todPickDare" -> todPick("dare")
                "todProposal" -> todProposal(data.str("text"))
                "todComplete" -> todComplete()
                "todChat" -> sendTodChat(data.str("text"), false)
                "todRp" -> sendTodChat(data.str("text"), true)
                "todReset" -> todReset()
                "watchUrl" -> watchSetUrl(data.str("url"))
                "watchAction" -> {
                    val p = data.objOrNull("patch") ?: JsonObject(emptyMap())
                    watchAction(WatchPatch(
                        playing = (p["playing"] as? JsonPrimitive)?.content?.toBooleanStrictOrNull(),
                        time = (p["time"] as? JsonPrimitive)?.content?.toDoubleOrNull(),
                        updatedAt = (p["updatedAt"] as? JsonPrimitive)?.content?.toLongOrNull()
                    ))
                }
                "watchChat" -> watchSendChat(data.str("text"))
                "roomChat" -> {
                    val s = shared.value
                    if (s != null) {
                        shared.value = s.copy(chat = s.chat + ChatLine(actorNick(), data.str("text"), System.currentTimeMillis()))
                        store.saveShared(shared.value!!)
                        if (isHost()) socket.sendState("menu", mapOf("room" to sharedToJson(shared.value!!)))
                    }
                }
            }
        } finally {
            myRole.value = prevRole
            actingRole = prevActing
        }
        if (pendingEndSession) {
            endSession()
            emitEvent("screenHome")
        }
        if (pendingReturnLobby) {
            runCatching { socket.sendNav("screenMenu") }
            emitEvent("screenMenu")
        }
    }

    // ===== утилиты =====

    private fun emitEvent(e: String) {
        scope.launch { _events.emit(e) }
    }

    fun makeRoomKey(): String {
        var key = ""
        repeat(6) { key += (('0'..'9').random()) }
        return key
    }

    private fun makeDistinctRoomId(prefix: String): String {
        val rand = (('A'..'Z') + ('0'..'9')).shuffled().take(4).joinToString("")
        val stamp = (System.currentTimeMillis() % 10000).toString().padStart(4, '0')
        return "$prefix-$stamp-$rand"
    }

    fun dismissOverlay() { overlay.value = null }

    fun leaveToMenu(emit: Boolean = true) {
        // Возврат из режима в лобби: комната и её игроки сохраняются,
        // чтобы у обоих осталось одно общее лобби.
        if (!isHost()) {
            runCatching { socket.sendIntent("leaveToMenu") }
        } else {
            runCatching { socket.sendNav("screenMenu") }
        }
        if (emit) emitEvent("screenMenu")
    }

    /** Уровень и таймер в «Загадках»: хозяин меняет у себя, гость шлёт намерение. */
    fun riddleSetSettings(level: String? = null, duration: Int? = null) {
        if (!isHost()) {
            val data = buildJsonObject {
                if (level != null) put("level", level)
                if (duration != null) put("duration", duration)
            }
            socket.sendIntent("riddleSettings", data)
            return
        }
        val room = riddle.value ?: return
        val newLevel = level?.takeIf { GameData.riddlesByLevel.containsKey(it) } ?: room.level
        val newDuration = duration?.takeIf { it in 10..120 } ?: room.duration
        if (newLevel == room.level && newDuration == room.duration) return
        val now = System.currentTimeMillis()
        if (newLevel != room.level && !room.finished) {
            // Сменили уровень — сразу выдаём загадку нового уровня.
            val next = RiddleLogic.pickRiddle(newLevel, emptyList(), Random.nextDouble())
            val data = GameData.riddlesByLevel[newLevel]?.get(next.index) ?: GameData.riddlesByLevel.getValue("easy").first()
            val current = RiddleData(q = data.q, a = data.a, h = data.h, i = next.index)
            saveRiddle(
                room.copy(
                    level = newLevel,
                    duration = newDuration,
                    current = current,
                    used = listOf(next.index),
                    attemptsLeft = GameData.MAX_ATTEMPTS,
                    lockedUntil = 0,
                    resultSeq = room.resultSeq + 1,
                    lastResult = null,
                    endTime = now + newDuration * 1000L,
                    answers = room.answers + RoomMessage(
                        nick = "ИИ",
                        text = "[${GameData.levelLabels[newLevel] ?: "Лёгкий"}] Загадка: ${current.q}",
                        isAi = true
                    )
                )
            )
        } else {
            saveRiddle(
                room.copy(
                    level = newLevel,
                    duration = newDuration,
                    endTime = now + newDuration * 1000L
                )
            )
        }
    }

    fun cleanup() {
        petCareJob?.cancel()
        petCareJob = null
        stopTicker()
        socket.disconnect()
        scope.cancel()
    }
}
