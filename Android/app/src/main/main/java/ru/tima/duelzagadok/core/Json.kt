package ru.tima.duelzagadok.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

val DuoJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
    isLenient = true
    explicitNulls = false
}

/** Удобные typed-аксессоры поверх JsonObject: комнаты хранятся как сырой JSON,
 *  чтобы хост и гость на старом веб-клиенте полностью понимали друг друга. */
fun JsonObject.str(key: String, def: String = ""): String =
    (this[key] as? JsonPrimitive)?.contentOrNull ?: def

fun JsonObject.int(key: String, def: Int = 0): Int =
    (this[key] as? JsonPrimitive)?.intOrNull ?: def

fun JsonObject.long(key: String, def: Long = 0L): Long =
    (this[key] as? JsonPrimitive)?.longOrNull ?: def

fun JsonObject.dbl(key: String, def: Double = 0.0): Double =
    (this[key] as? JsonPrimitive)?.doubleOrNull ?: def

fun JsonObject.bool(key: String, def: Boolean = false): Boolean =
    (this[key] as? JsonPrimitive)?.booleanOrNull ?: def

fun JsonObject.objOrNull(key: String): JsonObject? = (this[key] as? JsonObject)
fun JsonObject.arr(key: String): JsonArray = (this[key] as? JsonArray) ?: JsonArray(emptyList())

/** Строковый список из массива (null-элементы отбрасываются). */
fun JsonObject.stringList(key: String): List<String> =
    arr(key).mapNotNull { (it as? JsonPrimitive)?.contentOrNull }

fun JsonObject.mutableCopy(): LinkedHashMap<String, JsonElement> =
    LinkedHashMap(this)

fun Map<String, JsonElement>.toJsonObject(): JsonObject = JsonObject(this)

fun JsonObject.withMutate(block: (MutableMap<String, JsonElement>) -> Unit): JsonObject {
    val map = LinkedHashMap(this)
    block(map)
    return JsonObject(map)
}

fun JsonObject.without(key: String): JsonObject = JsonObject(LinkedHashMap(this).apply { remove(key) })

fun jstr(v: String?): JsonElement = if (v == null) JsonNull else JsonPrimitive(v)
fun jint(v: Int?): JsonElement = if (v == null) JsonNull else JsonPrimitive(v)
fun jlong(v: Long?): JsonElement = if (v == null) JsonNull else JsonPrimitive(v)
fun jbool(v: Boolean?): JsonElement = if (v == null) JsonNull else JsonPrimitive(v)
fun jdbl(v: Double?): JsonElement = if (v == null) JsonNull else JsonPrimitive(v)

/** Разбор объединённого массива игроков: [null, "Ник"] -> ["Хост", "Ник"] с дефолтами. */
fun JsonObject.players(defaultFirst: String = "Игрок 1", defaultSecond: String? = null): List<String> {
    val a = arr("players")
    val p0 = (a.getOrNull(0) as? JsonPrimitive)?.contentOrNull ?: defaultFirst
    val p1 = (a.getOrNull(1) as? JsonPrimitive)?.contentOrNull ?: defaultSecond.orEmpty()
    return listOf(p0, p1)
}
