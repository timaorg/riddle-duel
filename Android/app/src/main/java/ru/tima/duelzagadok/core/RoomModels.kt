package ru.tima.duelzagadok.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.encodeToJsonElement

/**
 * Модели комнат. Имена полей совпадают с JSON веб-версии v5_4_13.html,
 * чтобы нативный клиент мог играть в одной комнате с веб-клиентом.
 */
@Serializable
data class ChatLine(val nick: String = "", val text: String = "", val ts: Long = 0)

@Serializable
data class SharedRoom(
    val key: String = "",
    val modeRoomIds: Map<String, String> = emptyMap(),
    val players: List<String?> = listOf(null, null),
    val pets: List<String?> = listOf(null, null),
    val petAnims: List<String?> = listOf(null, null),
    val petOutfits: List<String?> = listOf(null, null),
    val selectedMode: String? = null,
    val modeBy: String? = null,
    val modeSeq: Int = 0,
    val chat: List<ChatLine> = emptyList(),
    val createdAt: Long = 0,
    val updatedAt: Long = 0
)

@Serializable
data class RiddleData(val q: String = "", val a: List<String> = emptyList(), val h: String = "", val i: Int = 0)

@Serializable
data class RoomMessage(
    val kind: String? = null,
    val nick: String? = null,
    val text: String? = null,
    val match: Boolean? = null,
    val wrong: Boolean? = null,
    val isAi: Boolean? = null
)

@Serializable
data class RiddleResult(
    val seq: Int = 0,
    val correct: Boolean = false,
    val answer: String = "",
    val duration: Long = 2200,
    val custom: String = "",
    val flashOnly: Boolean = false
)

@Serializable
data class RiddleRoom(
    val key: String = "",
    val level: String = "easy",
    val duration: Int = 20,
    val players: List<String?> = listOf(null, null),
    val scores: List<Int> = listOf(0, 0),
    val turn: Int = 0,
    val round: Int = 1,
    val maxRounds: Int = 6,
    val used: List<Int> = emptyList(),
    val current: RiddleData = RiddleData(),
    val attemptsLeft: Int = 3,
    val endTime: Long = 0,
    val lockedUntil: Long = 0,
    val finished: Boolean = false,
    val wish: String = "",
    val talk: List<ChatLine> = emptyList(),
    val answers: List<RoomMessage> = emptyList(),
    val paused: Boolean = false,
    val pausedLeft: Int? = null,
    val pausedAt: Long? = null,
    val answerRole: Int? = null,
    val resultSeq: Int = 0,
    val lastResult: RiddleResult? = null,
    val updatedAt: Long = 0
)

@Serializable
data class Piece(val color: String = "w", val king: Boolean = false)

@Serializable
data class CheckersRoom(
    val modeId: String = "mode:checkers:v1",
    val key: String = "",
    val players: List<String?> = listOf(null, null),
    val sides: Map<String, String> = mapOf("0" to "w", "1" to "b"),
    val board: List<List<Piece?>> = emptyList(),
    val turn: String = "w",
    val capturedWhite: Int = 0,
    val capturedBlack: Int = 0,
    val lockedCaptureFrom: List<Int>? = null,
    val finished: Boolean = false,
    val winner: String? = null,
    val reason: String = "",
    val chat: List<ChatLine> = emptyList(),
    val seq: Int = 0,
    val updatedAt: Long = 0
)

@Serializable
data class WordsAlert(val seq: Int = 0, val text: String = "")

@Serializable
data class WordsRoom(
    val modeId: String = "mode:words:v1",
    val key: String = "",
    val players: List<String?> = listOf(null, null),
    val scores: List<Int> = listOf(0, 0),
    val turn: Int = 0,
    val usedWords: List<String> = emptyList(),
    val messages: List<RoomMessage> = emptyList(),
    val seq: Int = 0,
    val updatedAt: Long = 0,
    val lastAlert: WordsAlert? = null
)

@Serializable
data class TodRoom(
    val modeId: String = "mode:tod:v1",
    val key: String = "",
    val players: List<String?> = listOf("Игрок 1", "Игрок 2"),
    val phase: String = "idle",
    val targetRole: Int? = null,
    val choice: String? = null,
    val taskText: String = "",
    val bottleAngle: Double = 0.0,
    val spinSeq: Int = 0,
    val messages: List<RoomMessage> = emptyList(),
    val seq: Int = 0,
    val updatedAt: Long = 0
)

@Serializable
data class WatchRoom(
    val modeId: String = "mode:watch:v1",
    val key: String = "",
    val players: List<String?> = listOf("Игрок 1", null),
    val url: String = "",
    val kind: String = "",
    val time: Double = 0.0,
    val playing: Boolean = false,
    val rate: Double = 1.0,
    val seq: Int = 0,
    val messages: List<RoomMessage> = emptyList(),
    val updatedAt: Long = 0
)

fun riddleToJson(r: RiddleRoom): JsonElement = DuoJson.encodeToJsonElement(r)
fun checkersToJson(r: CheckersRoom): JsonElement = DuoJson.encodeToJsonElement(r)
fun wordsToJson(r: WordsRoom): JsonElement = DuoJson.encodeToJsonElement(r)
fun todToJson(r: TodRoom): JsonElement = DuoJson.encodeToJsonElement(r)
fun watchToJson(r: WatchRoom): JsonElement = DuoJson.encodeToJsonElement(r)
fun sharedToJson(r: SharedRoom): JsonElement = DuoJson.encodeToJsonElement(r)
