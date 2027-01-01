package ru.tima.duelzagadok.core

import android.content.Context
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Локальное хранилище комнат на SharedPreferences (аналог localStorage веб-версии).
 * Ключи совпадают с веб-версией по смыслу, но пространство имён другое,
 * чтобы не конфликтовать с WebView.
 */
class RoomStore(context: Context) {
    private val prefs = context.getSharedPreferences("duoverseus_rooms", 0)

    fun get(key: String): JsonObject? {
        val raw = prefs.getString(key, null) ?: return null
        return try { DuoJson.parseToJsonElement(raw) as? JsonObject } catch (e: Exception) { null }
    }

    fun put(key: String, value: JsonObject) {
        prefs.edit().putString(key, DuoJson.encodeToString(JsonObject.serializer(), value)).apply()
    }

    fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }

    fun readShared(key: String): SharedRoom? = get(sharedKey(key))?.let { runCatching { DuoJson.decodeFromString<SharedRoom>(it.toString()) }.getOrNull() }
    fun saveShared(room: SharedRoom) = put(sharedKey(room.key), DuoJson.encodeToJsonElement(room) as JsonObject)

    fun readRiddle(key: String): RiddleRoom? = get(riddleKey(key))?.let { runCatching { DuoJson.decodeFromString<RiddleRoom>(it.toString()) }.getOrNull() }
    fun saveRiddle(room: RiddleRoom) = put(riddleKey(room.key), DuoJson.encodeToJsonElement(room) as JsonObject)

    fun readCheckers(key: String): CheckersRoom? = get(checkersKey(key))?.let { runCatching { DuoJson.decodeFromString<CheckersRoom>(it.toString()) }.getOrNull() }
    fun saveCheckers(room: CheckersRoom) = put(checkersKey(room.key), DuoJson.encodeToJsonElement(room) as JsonObject)

    fun readWords(key: String): WordsRoom? = get(wordsKey(key))?.let { runCatching { DuoJson.decodeFromString<WordsRoom>(it.toString()) }.getOrNull() }
    fun saveWords(room: WordsRoom) = put(wordsKey(room.key), DuoJson.encodeToJsonElement(room) as JsonObject)

    fun readTod(key: String): TodRoom? = get(todKey(key))?.let { runCatching { DuoJson.decodeFromString<TodRoom>(it.toString()) }.getOrNull() }
    fun saveTod(room: TodRoom) = put(todKey(room.key), DuoJson.encodeToJsonElement(room) as JsonObject)

    fun readWatch(key: String): WatchRoom? = get(watchKey(key))?.let { runCatching { DuoJson.decodeFromString<WatchRoom>(it.toString()) }.getOrNull() }
    fun saveWatch(room: WatchRoom) = put(watchKey(room.key), DuoJson.encodeToJsonElement(room) as JsonObject)

    companion object {
        fun sharedKey(key: String) = "duel_shared_menu_$key"
        fun riddleKey(key: String) = "riddle_room_$key"
        fun checkersKey(key: String) = "mode:checkers:v1:room:$key"
        fun wordsKey(key: String) = "mode:words:v1:room:$key"
        fun todKey(key: String) = "mode:tod:v1:room:$key"
        fun watchKey(key: String) = "mode:watch:v1:room:$key"
        const val CHOSEN_MODE = "duel_chosen_mode"
        const val CHOSEN_PET = "duel_chosen_pet"
        const val PET_ANIM = "duel_pet_anim"
        const val PET_OUTFIT = "duel_pet_outfit"
        const val PET_CARE = "duel_pet_care"
        const val PET_LIVING_MIGRATED = "duel_pet_living_v1"
        const val SESSION_ROOM = "duel_session_room"
        const val LAST_NICK = "duel_last_nick"
        const val BANNED_ROOMS = "duel_banned_rooms"
    }

    /** Выбранный в окне выбора режим (переживает перезапуск приложения). */
    fun chosenMode(): Mode? = prefs.getString(CHOSEN_MODE, null)?.let { id -> Mode.entries.firstOrNull { it.id == id } }

    fun saveChosenMode(mode: Mode) {
        prefs.edit().putString(CHOSEN_MODE, mode.id).apply()
    }

    /** Выбранный питомец (id модели); переживает перезапуск приложения. */
    fun chosenPet(): String = (prefs.getString(CHOSEN_PET, "") ?: "").ifEmpty { "cat" }

    fun saveChosenPet(id: String) {
        prefs.edit().putString(CHOSEN_PET, id).apply()
    }

    /** Выбранная анимация питомца (idle/dance/waltz/lezginka/somersault/sleep). */
    fun petAnim(): String = prefs.getString(PET_ANIM, "idle") ?: "idle"

    fun savePetAnim(anim: String) {
        prefs.edit().putString(PET_ANIM, anim).apply()
    }

    /** Выбранный наряд питомца ("" — без наряда). */
    fun petOutfit(): String = prefs.getString(PET_OUTFIT, "") ?: ""

    fun savePetOutfit(outfit: String) {
        prefs.edit().putString(PET_OUTFIT, outfit).apply()
    }

    /** Однократная миграция на живого питомца (Vuena). */
    fun petLivingMigrated(): Boolean = prefs.getBoolean(PET_LIVING_MIGRATED, false)

    fun setPetLivingMigrated() { prefs.edit().putBoolean(PET_LIVING_MIGRATED, true).apply() }

    /** Состояние питомца (настроение/сытость/энергия). */
    fun petCare(): PetCare {
        val raw = prefs.getString(PET_CARE, null) ?: return PetCare()
        return runCatching { DuoJson.decodeFromString<PetCare>(raw) }.getOrDefault(PetCare())
    }

    fun savePetCare(care: PetCare) {
        val raw = runCatching { DuoJson.encodeToString(care) }.getOrNull() ?: return
        prefs.edit().putString(PET_CARE, raw).apply()
    }

    fun saveSession(key: String, role: Int, nick: String) {
        val o = buildJsonObject {
            put("key", key); put("role", role); put("nick", nick)
        }
        put(SESSION_ROOM, o)
    }

    fun session(): Triple<String, Int, String>? {
        val o = get(SESSION_ROOM) ?: return null
        return Triple(o.str("key"), o.int("role"), o.str("nick"))
    }

    fun clearSession() { remove(SESSION_ROOM) }

    /** Удаляет все локальные данные комнаты и её режимов (при выходе). */
    fun clearAllRoomData(shared: SharedRoom?, sharedKey: String) {
        val keys = mutableSetOf<String>()
        if (sharedKey.isNotEmpty()) keys.add(sharedKey)
        if (shared != null) {
            if (shared.key.isNotEmpty()) keys.add(shared.key)
            shared.modeRoomIds.values.forEach { if (it.isNotEmpty()) keys.add(it) }
        }
        for (k in keys) {
            remove(sharedKey(k))
            remove(riddleKey(k))
            remove(checkersKey(k))
            remove(wordsKey(k))
            remove(todKey(k))
            remove(watchKey(k))
        }
        clearSession()
    }

    /**
     * Полная очистка локальных данных комнат и режимов (при выходе из режима).
     * Удаляет все сохранённые комнаты по известным префиксам, а не только текущую,
     * чтобы старая сессия не могла всплыть снова.
     */
    fun clearAllLocalRoomState() {
        val prefixes = listOf(
            "duel_shared_menu_", "riddle_room_",
            "mode:checkers:v1:room:", "mode:words:v1:room:",
            "mode:tod:v1:room:", "mode:watch:v1:room:"
        )
        val doomed = prefs.all.keys.filter { k ->
            k == SESSION_ROOM || prefixes.any { k.startsWith(it) }
        }
        val ed = prefs.edit()
        doomed.forEach { ed.remove(it) }
        ed.apply()
    }

    /** Запрет восстановления комнаты после явного выхода. */
    fun banRoom(key: String) {
        if (key.isEmpty()) return
        val set = bannedRooms().toMutableSet()
        set.add(key.uppercase())
        prefs.edit().putString(BANNED_ROOMS, set.joinToString(",")).apply()
    }

    fun unbanRoom(key: String) {
        val set = bannedRooms().toMutableSet()
        set.remove(key.uppercase())
        prefs.edit().putString(BANNED_ROOMS, set.joinToString(",")).apply()
    }

    fun isRoomBanned(key: String): Boolean = bannedRooms().contains(key.uppercase())

    private fun bannedRooms(): Set<String> =
        prefs.getString(BANNED_ROOMS, "").orEmpty().split(",").filter { it.isNotBlank() }.toSet()

    fun lastNick(): String = prefs.getString(LAST_NICK, "").orEmpty()
    fun saveLastNick(nick: String) { prefs.edit().putString(LAST_NICK, nick).apply() }
}
