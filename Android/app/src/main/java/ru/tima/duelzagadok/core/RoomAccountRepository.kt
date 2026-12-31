package ru.tima.duelzagadok.core

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue
import kotlinx.coroutines.tasks.await

/**
 * Сохранение общего состояния комнаты в аккаунт (roomStates/{uid}.sharedRooms),
 * как в v5_4_13.html: позволяет вернуться в комнату после переустановки/перезапуска.
 */
class RoomAccountRepository(private val context: Context) {
    private val db: FirebaseFirestore by lazy { FirebaseInit.db(context) }
    private val auth: FirebaseAuth by lazy { FirebaseInit.auth(context) }

    fun uid(): String = auth.currentUser?.uid.orEmpty()

    suspend fun saveSharedRoom(room: SharedRoom) {
        val u = uid()
        if (u.isEmpty() || room.key.isEmpty()) return
        try {
            val snapshot = mapOf(
                "key" to room.key,
                "players" to room.players,
                "chat" to room.chat.takeLast(100).map { mapOf("nick" to it.nick, "text" to it.text, "ts" to it.ts) },
                "modeRoomIds" to room.modeRoomIds,
                "selectedMode" to room.selectedMode,
                "modeSeq" to room.modeSeq,
                "updatedAt" to System.currentTimeMillis()
            )
            db.collection("roomStates").document(u).set(
                mapOf(
                    "uid" to u,
                    "sharedRooms" to mapOf(room.key to snapshot),
                    "updatedAt" to System.currentTimeMillis()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            ).await()
        } catch (_: Exception) {}
    }

    /** Удаляет комнату из сохранённых в аккаунте (чтобы выход не восстановился). */
    suspend fun deleteRoom(key: String) {
        val u = uid()
        if (u.isEmpty() || key.isEmpty()) return
        try {
            val doc = db.collection("roomStates").document(u)
            val snap = doc.get().await()
            val rooms = (snap.data?.get("sharedRooms") as? Map<*, *>)?.toMutableMap() ?: return
            rooms.remove(key)
            if (rooms.isEmpty()) {
                doc.delete().await()
            } else {
                doc.set(
                    mapOf("sharedRooms" to rooms, "updatedAt" to System.currentTimeMillis()),
                    com.google.firebase.firestore.SetOptions.merge()
                ).await()
            }
        } catch (_: Exception) {}
    }

    /** Удаляет все сохранённые в аккаунте комнаты (жёсткий сброс сессии). */
    suspend fun clearAllRooms() {
        val u = uid()
        if (u.isEmpty()) return
        try {
            db.collection("roomStates").document(u).delete().await()
        } catch (_: Exception) {}
    }

    /** Возвращает самую свежую сохранённую комнату или null. */
    suspend fun restoreSharedRoom(): SharedRoom? {
        val u = uid()
        if (u.isEmpty()) return null
        return try {
            val snap = db.collection("roomStates").document(u).get().await()
            if (!snap.exists()) return null
            val rooms = snap.data?.get("sharedRooms") as? Map<*, *> ?: return null
            val latest = rooms.values
                .filterIsInstance<Map<*, *>>()
                .maxByOrNull { (it["updatedAt"] as? Number)?.toLong() ?: 0L }
                ?: return null
            val key = (latest["key"] as? String) ?: return null
            val players = (latest["players"] as? List<*>)?.map { it as? String ?: "" } ?: listOf("", "")
            val modeIds = (latest["modeRoomIds"] as? Map<*, *>)?.entries
                ?.mapNotNull { e -> (e.key as? String)?.let { k -> k to ((e.value as? String) ?: "") } }
                ?.toMap() ?: emptyMap()
            val chat = (latest["chat"] as? List<*>)?.filterIsInstance<Map<*, *>>()?.map { m ->
                ChatLine(
                    nick = (m["nick"] as? String) ?: "",
                    text = (m["text"] as? String) ?: "",
                    ts = (m["ts"] as? Number)?.toLong() ?: 0L
                )
            } ?: emptyList()
            SharedRoom(
                key = key,
                modeRoomIds = modeIds,
                players = players.take(2),
                selectedMode = latest["selectedMode"] as? String,
                modeSeq = (latest["modeSeq"] as? Number)?.toInt() ?: 0,
                chat = chat,
                updatedAt = (latest["updatedAt"] as? Number)?.toLong() ?: 0L
            )
        } catch (_: Exception) {
            null
        }
    }
}
