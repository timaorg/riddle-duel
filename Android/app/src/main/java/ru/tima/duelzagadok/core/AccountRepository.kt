package ru.tima.duelzagadok.core

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class UserProfile(
    val uid: String = "",
    val nick: String = "",
    val username: String = "",
    val email: String = "",
    val photo: String = ""
)

class AccountRepository(private val context: Context) {
    private val auth: FirebaseAuth by lazy { FirebaseInit.auth(context) }
    private val db: FirebaseFirestore by lazy { FirebaseInit.db(context) }

    private val _user = MutableStateFlow<FirebaseUser?>(auth.currentUser)
    val user: StateFlow<FirebaseUser?> = _user

    private val _profile = MutableStateFlow<UserProfile?>(null)
    val profile: StateFlow<UserProfile?> = _profile

    init {
        auth.addAuthStateListener { _user.value = it.currentUser }
    }

    val currentUser: FirebaseUser? get() = auth.currentUser
    val uid: String get() = auth.currentUser?.uid.orEmpty()

    fun displayName(): String {
        val p = _profile.value
        if (!p?.nick.isNullOrEmpty()) return p!!.nick
        val u = auth.currentUser
        return u?.displayName
            ?: u?.email?.substringBefore("@")
            ?: ""
    }

    fun photo(): String = _profile.value?.photo?.takeIf { it.isNotEmpty() } ?: auth.currentUser?.photoUrl?.toString().orEmpty()

    suspend fun signIn(email: String, password: String) {
        auth.signInWithEmailAndPassword(email.trim().lowercase(), password).await()
        refreshProfile()
    }

    suspend fun register(email: String, password: String) {
        val result = auth.createUserWithEmailAndPassword(email.trim().lowercase(), password).await()
        result.user?.sendEmailVerification()?.await()
        refreshProfile()
    }

    /** Вход через Google: обменивает Google ID-токен на сессию Firebase. */
    suspend fun signInWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential).await()
        refreshProfile()
    }

    suspend fun sendPasswordReset(email: String) {
        auth.sendPasswordResetEmail(email.trim().lowercase()).await()
    }

    suspend fun sendEmailVerification() {
        auth.currentUser?.sendEmailVerification()?.await()
    }

    suspend fun changePassword(newPassword: String) {
        auth.currentUser?.updatePassword(newPassword)?.await()
    }

    fun signOut() {
        auth.signOut()
        _profile.value = null
    }

    /** Загрузка профиля из users/{uid}; при отсутствии — создание базового. */
    suspend fun refreshProfile() {
        val u = auth.currentUser ?: run { _profile.value = null; return }
        try {
            val snap = db.collection("users").document(u.uid).get().await()
            if (snap.exists()) {
                val d = snap.data ?: emptyMap()
                _profile.value = UserProfile(
                    uid = u.uid,
                    nick = (d["nick"] as? String) ?: "",
                    username = (d["username"] as? String) ?: "",
                    email = (d["email"] as? String) ?: (u.email ?: ""),
                    photo = (d["photo"] as? String) ?: ""
                )
            } else {
                val base = UserProfile(
                    uid = u.uid,
                    nick = u.displayName ?: (u.email?.substringBefore("@") ?: "Игрок"),
                    username = "",
                    email = u.email ?: "",
                    photo = u.photoUrl?.toString() ?: ""
                )
                db.collection("users").document(u.uid).set(
                    mapOf(
                        "nick" to base.nick,
                        "email" to base.email,
                        "photo" to base.photo,
                        "uid" to u.uid,
                        "createdAt" to System.currentTimeMillis()
                    ),
                    SetOptions.merge()
                ).await()
                _profile.value = base
            }
            syncPublicProfile()
        } catch (e: Exception) {
            _profile.value = UserProfile(uid = u.uid, nick = u.email?.substringBefore("@") ?: "Игрок", email = u.email ?: "")
        }
    }

    /** Обновление публичной визитки для поиска друзей. */
    suspend fun syncPublicProfile() {
        val u = auth.currentUser ?: return
        val p = _profile.value ?: return
        try {
            db.collection("publicProfiles").document(u.uid).set(
                mapOf(
                    "uid" to u.uid,
                    "nick" to p.nick,
                    "nickLower" to p.nick.lowercase(),
                    "username" to p.username,
                    "usernameLower" to p.username.lowercase(),
                    "photo" to p.photo,
                    "updatedAt" to System.currentTimeMillis()
                ),
                SetOptions.merge()
            ).await()
        } catch (_: Exception) {}
    }

    private suspend fun ensureUsernameFree(username: String) {
        val lower = username.lowercase()
        if (lower.isEmpty()) return
        val snap = db.collection("publicProfiles").whereEqualTo("usernameLower", lower).limit(1).get().await()
        if (!snap.isEmpty) {
            val docId = snap.documents.first().id
            if (docId != auth.currentUser?.uid) error("Юзернейм уже занят")
        }
    }

    /** Сохранение ника/юзернейма/фото в users/{uid} и publicProfiles/{uid}. */
    suspend fun saveProfile(fields: Map<String, Any?>, checkUsername: Boolean = true) {
        val u = auth.currentUser ?: error("Войдите в аккаунт, чтобы сохранить профиль")
        val patch = LinkedHashMap<String, Any>()
        patch["email"] = u.email ?: ""
        patch["updatedAt"] = System.currentTimeMillis()
        for ((k, v) in fields) if (v != null) patch[k] = v
        val username = fields["username"] as? String
        if (checkUsername && username != null) ensureUsernameFree(username)
        if (patch.containsKey("username")) patch["usernameLower"] = (patch["username"] as? String).orEmpty().lowercase()
        withContext(Dispatchers.IO) {
            db.collection("users").document(u.uid).set(patch, SetOptions.merge()).await()
        }
        val cur = _profile.value ?: UserProfile(uid = u.uid)
        _profile.value = cur.copy(
            nick = (fields["nick"] as? String) ?: cur.nick,
            username = (fields["username"] as? String) ?: cur.username,
            photo = (fields["photo"] as? String) ?: cur.photo,
            email = u.email ?: cur.email
        )
        syncPublicProfile()
    }

    /** Аватар как data-URL (jpeg, как в веб-версии), размер 128px задаётся вызывающим. */
    suspend fun saveAvatar(dataUrl: String) {
        saveProfile(mapOf("photo" to dataUrl), checkUsername = false)
    }

    suspend fun clearAvatar() {
        saveProfile(mapOf("photo" to ""), checkUsername = false)
    }

    suspend fun updateAuthNick(nick: String) {
        auth.currentUser?.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(nick).build())?.await()
    }

    companion object {
        fun authErrorText(code: String?, fallback: String = "Не удалось войти"): String = when (code) {
            "ERROR_INVALID_EMAIL" -> "Проверьте правильность email."
            "ERROR_MISSING_PASSWORD" -> "Введите пароль."
            "ERROR_WEAK_PASSWORD" -> "Пароль слишком простой. Нужно минимум 6 символов."
            "ERROR_EMAIL_ALREADY_IN_USE" -> "Этот email уже зарегистрирован. Нажмите «Войти»."
            "ERROR_USER_NOT_FOUND", "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD" -> "Неверный email или пароль."
            "ERROR_TOO_MANY_REQUESTS" -> "Слишком много попыток. Подождите немного и попробуйте снова."
            "ERROR_NETWORK_REQUEST_FAILED" -> "Нет связи с сервером входа. Проверьте интернет и попробуйте снова."
            "ERROR_OPERATION_NOT_ALLOWED" -> "Вход по email и паролю выключен в проекте Firebase."
            "ERROR_REQUIRES_RECENT_LOGIN" -> "Выйдите и войдите заново, затем смените пароль."
            else -> fallback
        }
    }
}
