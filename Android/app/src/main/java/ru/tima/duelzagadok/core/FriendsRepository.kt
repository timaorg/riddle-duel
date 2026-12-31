package ru.tima.duelzagadok.core

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

data class FriendItem(
    val uid: String = "",
    val nick: String = "",
    val username: String = "",
    val photo: String = ""
)

data class FriendRequestItem(
    val from: String = "",
    val nick: String = "",
    val username: String = "",
    val photo: String = ""
)

data class ChatMessageItem(
    val uid: String = "",
    val nick: String = "",
    val text: String = "",
    val ts: Long = 0
)

data class InviteItem(
    val from: String = "",
    val fromNick: String = "",
    val fromPhoto: String = "",
    val roomKey: String = "",
    val ts: Long = 0
)

/**
 * Друзья, заявки, личные чаты и приглашения в комнаты.
 * Схема Firestore повторяет v5_4_13.html:
 *  - friendships/{pairKey}: members [a,b], profiles {uid:{nick,photo,username}}, ts
 *  - friendRequests/{uid}/items/{from}: from,to,nick,username,photo,ts
 *  - chats/{pairKey}/messages/{id}: uid,nick,text,ts,members
 *  - invites/{uid}/items/{from}: from,fromNick,fromPhoto,roomKey,ts
 */
class FriendsRepository(private val context: Context) {
    private val db: FirebaseFirestore by lazy { FirebaseInit.db(context) }
    private val auth: FirebaseAuth by lazy { FirebaseInit.auth(context) }
    private val uid: String get() = auth.currentUser?.uid.orEmpty()

    private var friendsListeners = mutableListOf<ListenerRegistration>()

    fun pairKey(a: String, b: String): String =
        listOf(a, b).sorted().joinToString("__")

    fun friendshipDoc(a: String, b: String) =
        db.collection("friendships").document(pairKey(a, b))

    fun chatCollection(a: String, b: String) =
        db.collection("chats").document(pairKey(a, b)).collection("messages")

    /** Поток друзей: слушаем friendships, где uid в members. */
    fun friendsFlow(): Flow<List<FriendItem>> = callbackFlow {
        val me = uid
        if (me.isEmpty()) { trySend(emptyList()); awaitClose { }; return@callbackFlow }
        val reg = db.collection("friendships")
            .whereArrayContains("members", me)
            .addSnapshotListener { snap, _ ->
                val list = snap?.documents?.mapNotNull { d ->
                    val data = d.data ?: emptyMap<String, Any?>()
                    val members = (data["members"] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                    val other = members.firstOrNull { it != me } ?: return@mapNotNull null
                    val profiles = data["profiles"] as? Map<*, *> ?: emptyMap<Any?, Any?>()
                    val prof = profiles[other] as? Map<*, *> ?: emptyMap<Any?, Any?>()
                    FriendItem(
                        uid = other,
                        nick = (prof["nick"] as? String) ?: "Игрок",
                        photo = (prof["photo"] as? String) ?: "",
                        username = (prof["username"] as? String) ?: ""
                    )
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    /** Поток входящих заявок. */
    fun incomingRequestsFlow(): Flow<List<FriendRequestItem>> = callbackFlow {
        val me = uid
        if (me.isEmpty()) { trySend(emptyList()); awaitClose { }; return@callbackFlow }
        val reg = db.collection("friendRequests").document(me).collection("items")
            .addSnapshotListener { snap, _ ->
                val list = snap?.documents?.map { d ->
                    val data = d.data ?: emptyMap<String, Any?>()
                    FriendRequestItem(
                        from = (data["from"] as? String) ?: d.id,
                        nick = (data["nick"] as? String) ?: "Игрок",
                        username = (data["username"] as? String) ?: "",
                        photo = (data["photo"] as? String) ?: ""
                    )
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    /** Поток приглашений в комнаты. */
    fun invitesFlow(): Flow<List<InviteItem>> = callbackFlow {
        val me = uid
        if (me.isEmpty()) { trySend(emptyList()); awaitClose { }; return@callbackFlow }
        val reg = db.collection("invites").document(me).collection("items")
            .addSnapshotListener { snap, _ ->
                val list = snap?.documents?.map { d ->
                    val data = d.data ?: emptyMap<String, Any?>()
                    InviteItem(
                        from = (data["from"] as? String) ?: d.id,
                        fromNick = (data["fromNick"] as? String) ?: "Друг",
                        fromPhoto = (data["fromPhoto"] as? String) ?: "",
                        roomKey = (data["roomKey"] as? String) ?: "",
                        ts = (data["ts"] as? Number)?.toLong() ?: 0L
                    )
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    /** Поток сообщений личного чата с другом. */
    fun chatFlow(friendUid: String): Flow<List<ChatMessageItem>> = callbackFlow {
        val me = uid
        if (me.isEmpty() || friendUid.isEmpty()) { trySend(emptyList()); awaitClose { }; return@callbackFlow }
        val reg = chatCollection(me, friendUid)
            .whereArrayContains("members", me)
            .limit(200)
            .addSnapshotListener { snap, _ ->
                val list = (snap?.documents ?: emptyList()).map { d ->
                    val data = d.data ?: emptyMap<String, Any?>()
                    ChatMessageItem(
                        uid = (data["uid"] as? String) ?: "",
                        nick = (data["nick"] as? String) ?: "Игрок",
                        text = (data["text"] as? String) ?: "",
                        ts = (data["ts"] as? Number)?.toLong() ?: 0L
                    )
                }.sortedBy { it.ts }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun sendFriendChat(friendUid: String, nick: String, text: String) {
        val me = uid
        if (me.isEmpty()) error("Сначала войдите в аккаунт")
        if (friendUid.isEmpty()) error("Выберите друга")
        chatCollection(me, friendUid).add(
            mapOf(
                "uid" to me,
                "nick" to nick,
                "text" to text,
                "ts" to System.currentTimeMillis(),
                "members" to listOf(me, friendUid)
            )
        ).await()
    }

    /** Поиск пользователя по ID, username или нику (publicProfiles). */
    suspend fun findUser(query: String): Map<String, Any?>? {
        val raw = query.trim()
        if (raw.isEmpty()) return null
        val q = raw.trimStart('@')
        try {
            val byId = db.collection("publicProfiles").document(raw).get().await()
            if (byId.exists()) return withUid(byId.data, byId.id)
            val byUname = db.collection("publicProfiles")
                .whereEqualTo("usernameLower", q.lowercase()).limit(1).get().await()
            if (!byUname.isEmpty) {
                val d = byUname.documents.first()
                return withUid(d.data, d.id)
            }
            val byNick = db.collection("publicProfiles")
                .whereEqualTo("nickLower", q.lowercase()).limit(1).get().await()
            if (!byNick.isEmpty) {
                val d = byNick.documents.first()
                return withUid(d.data, d.id)
            }
        } catch (_: Exception) {}
        return null
    }

    private fun withUid(data: Map<String, Any?>?, id: String): Map<String, Any?>? {
        if (data == null) return null
        val out = LinkedHashMap<String, Any?>(data)
        out["uid"] = id
        return out
    }

    suspend fun addFriend(query: String, myNick: String, myUsername: String, myPhoto: String): String {
        val me = uid
        if (me.isEmpty()) error("Сначала войдите в аккаунт")
        val target = findUser(query) ?: error("Пользователь не найден")
        val targetUid = target["uid"] as? String ?: error("Пользователь не найден")
        if (targetUid == me) error("Это вы")
        db.collection("friendRequests").document(targetUid).collection("items").document(me)
            .set(
                mapOf(
                    "from" to me,
                    "to" to targetUid,
                    "nick" to myNick.ifEmpty { "Игрок" },
                    "username" to myUsername,
                    "photo" to myPhoto,
                    "ts" to System.currentTimeMillis()
                )
            ).await()
        return "Заявка отправлена"
    }

    suspend fun acceptFriend(req: FriendRequestItem, myNick: String, myPhoto: String, myUsername: String) {
        val me = uid
        if (me.isEmpty()) return
        val other = req.from
        if (other.isEmpty() || other == me) return
        val otherSnap = db.collection("publicProfiles").document(other).get().await()
        val otherData = otherSnap.data ?: emptyMap<String, Any?>()
        val profiles = mapOf(
            me to mapOf(
                "nick" to myNick,
                "photo" to myPhoto,
                "username" to myUsername
            ),
            other to mapOf(
                "nick" to ((otherData["nick"] as? String) ?: req.nick),
                "photo" to ((otherData["photo"] as? String) ?: req.photo),
                "username" to ((otherData["username"] as? String) ?: req.username)
            )
        )
        friendshipDoc(me, other).set(
            mapOf(
                "members" to listOf(me, other).sorted(),
                "profiles" to profiles,
                "ts" to System.currentTimeMillis()
            )
        ).await()
        db.collection("friendRequests").document(me).collection("items").document(other).delete().await()
    }

    suspend fun rejectFriend(req: FriendRequestItem) {
        val me = uid
        if (me.isEmpty()) return
        db.collection("friendRequests").document(me).collection("items").document(req.from).delete().await()
    }

    suspend fun removeFriend(friendUid: String) {
        val me = uid
        if (me.isEmpty()) return
        friendshipDoc(me, friendUid).delete().await()
    }

    /** Убрать приглашение после входа в комнату. */
    suspend fun dismissInvite(fromUid: String) {
        val me = uid
        if (me.isEmpty() || fromUid.isEmpty()) return
        db.collection("invites").document(me).collection("items").document(fromUid).delete().await()
    }

    /**
     * Приглашение друга в комнату.
     * Правила Firestore разрешают только create для invites/{uid}/items/{from},
     * поэтому повторное приглашение тому же другу (документ уже существует)
     * сначала удаляем, а потом создаём заново — иначе «Не удалось пригласить».
     */
    suspend fun inviteFriend(friendUid: String, roomKey: String, myNick: String, myPhoto: String) {
        val me = uid
        if (me.isEmpty()) error("Сначала войдите в аккаунт")
        if (roomKey.isEmpty()) error("Комната ещё не создана")
        val doc = db.collection("invites").document(friendUid).collection("items").document(me)
        // Документ мог остаться от прошлого приглашения — update правилами запрещён.
        runCatching { doc.delete().await() }
        doc.set(
            mapOf(
                "from" to me,
                "fromNick" to myNick.ifEmpty { "Игрок" },
                "fromPhoto" to myPhoto,
                "roomKey" to roomKey,
                "ts" to System.currentTimeMillis()
            )
        ).await()
    }
}
