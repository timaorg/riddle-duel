package ru.tima.duelzagadok.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import ru.tima.duelzagadok.core.AccountRepository
import ru.tima.duelzagadok.ui.AccentButton
import ru.tima.duelzagadok.ui.DuoTextField
import ru.tima.duelzagadok.ui.ErrorText
import ru.tima.duelzagadok.ui.GhostButton
import ru.tima.duelzagadok.ui.GlassCard
import ru.tima.duelzagadok.ui.DuoGlassChipStyle
import ru.tima.duelzagadok.ui.DuoGlassPanelStyle
import ru.tima.duelzagadok.ui.duoGlass
import ru.tima.duelzagadok.ui.SectionTitle
import ru.tima.duelzagadok.ui.TopBar
import ru.tima.duelzagadok.ui.theme.DuoColors
import java.io.ByteArrayOutputStream
import java.util.Base64 as JBase64

@Composable
fun AvatarView(photo: String, size: Int = 48, modifier: Modifier = Modifier) {
    val shape = CircleShape
    if (photo.startsWith("data:image")) {
        val base64 = photo.substringAfter(",")
        val bmp = remember(photo) {
            runCatching {
                val raw = if (base64.contains("+") || base64.contains("/")) base64 else base64
                val bytes = if (android.os.Build.VERSION.SDK_INT >= 26) {
                    java.util.Base64.getDecoder().decode(cleanBase64(base64))
                } else {
                    android.util.Base64.decode(cleanBase64(base64), Base64.DEFAULT)
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
        if (bmp != null) {
            Image(
                bitmap = bmp, contentDescription = null,
                modifier = modifier.size(size.dp).clip(shape)
            )
        } else FallbackAvatar(size, modifier)
    } else if (photo.isNotEmpty()) {
        AsyncImage(
            model = photo, contentDescription = null,
            modifier = modifier.size(size.dp).clip(shape)
        )
    } else {
        FallbackAvatar(size, modifier)
    }
}

private fun cleanBase64(s: String): String {
    val raw = s.trim()
    val rem = raw.length % 4
    return if (rem == 0) raw else raw + "=".repeat(4 - rem)
}

@Composable
private fun FallbackAvatar(size: Int, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(size.dp).clip(CircleShape).background(Color(0xFF6B7280)),
        contentAlignment = Alignment.Center
    ) { Text("👤", fontSize = (size * 0.5f).sp) }
}

@Composable
fun AuthScreen(
    account: AccountRepository,
    onBack: () -> Unit,
    onSuccess: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf("login") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)
    ) {
        TopBar("Вход в аккаунт", onBack = onBack)
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccentButton("Войти", Modifier.weight(1f)) { mode = "login"; error = "" }
                GhostButton("Создать аккаунт", Modifier.weight(1f)) { mode = "register"; error = "" }
            }
        }
        Spacer(Modifier.height(8.dp))
        GoogleSignInButton(
            account = account,
            enabled = !busy,
            onBusy = { b, msg -> busy = b; error = msg },
            onSuccess = { password = ""; error = ""; onSuccess() }
        )
        Spacer(Modifier.height(8.dp))
        DuoTextField(email, { email = it }, "you@example.com", Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        DuoTextField(
            password, { password = it }, "Минимум 6 символов", Modifier.fillMaxWidth(),
            password = !showPassword, onImeAction = { }
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
            GhostButton(if (showPassword) "Скрыть пароль" else "Показать пароль", Modifier.weight(1f)) { showPassword = !showPassword }
            GhostButton("Забыли пароль?", Modifier.weight(1f)) {
                scope.launch {
                    if (email.isBlank()) { error = "Введите email."; return@launch }
                    runCatching { account.sendPasswordReset(email) }
                        .onSuccess { error = "Письмо для сброса пароля отправлено на $email" ; Toast.makeText(ctx, "Письмо отправлено", Toast.LENGTH_SHORT).show() }
                        .onFailure { error = AccountRepository.authErrorText(it.message, "Не удалось отправить письмо") }
                }
            }
        }
        ErrorText(error)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentButton(if (mode == "register") "Создать аккаунт" else "Войти", Modifier.weight(1f), enabled = !busy) {
                if (email.isBlank()) { error = "Введите email."; return@AccentButton }
                if (password.length < 6) { error = "Пароль должен быть минимум 6 символов."; return@AccentButton }
                busy = true; error = if (mode == "register") "Создаём аккаунт..." else "Входим..."
                scope.launch {
                    runCatching {
                        if (mode == "register") account.register(email, password) else account.signIn(email, password)
                    }.onSuccess {
                        password = ""
                        error = ""
                        onSuccess()
                    }.onFailure { e ->
                        error = AccountRepository.authErrorText(e.message, "Не удалось войти")
                    }
                    busy = false
                }
            }
            GhostButton("Отмена", Modifier.weight(1f)) { onBack() }
        }
        Text(
            "В аккаунте сохраняются профиль, друзья, переписка и приглашения в комнаты.",
            color = DuoColors.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun GoogleSignInButton(
    account: AccountRepository,
    enabled: Boolean,
    onBusy: (Boolean, String) -> Unit,
    onSuccess: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()

    GhostButton("Войти через Google", Modifier.fillMaxWidth(), enabled = enabled) {
        onBusy(true, "Входим через Google...")
        scope.launch {
            var message = ""
            var ok = false
            try {
                val manager = CredentialManager.create(ctx)
                val option = GetGoogleIdOption.Builder()
                    .setServerClientId(ru.tima.duelzagadok.core.FirebaseInit.GOOGLE_WEB_CLIENT_ID)
                    .setFilterByAuthorizedAccounts(false)
                    .setAutoSelectEnabled(false)
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(option)
                    .build()
                val credential = manager.getCredential(ctx, request).credential
                val idToken = extractGoogleIdToken(credential)
                if (!idToken.isNullOrEmpty()) {
                    account.signInWithGoogle(idToken)
                    ok = true
                } else {
                    message = "Google не вернул данные для входа"
                }
            } catch (e: GetCredentialCancellationException) {
                message = ""
            } catch (e: Exception) {
                message = "Не удалось войти через Google: ${e.message ?: ""}"
            }
            onBusy(false, message)
            if (ok) onSuccess()
        }
    }
}

/** Credential Manager отдаёт Google-токен как CustomCredential с типом Google ID. */
private fun extractGoogleIdToken(credential: androidx.credentials.Credential): String? = runCatching {
    when {
        credential is GoogleIdTokenCredential -> credential.idToken
        credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL ->
            GoogleIdTokenCredential.createFrom(credential.data).idToken
        else -> null
    }
}.getOrNull()

@Composable
fun ProfileScreen(
    account: AccountRepository,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAuth: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val user by account.user.collectAsState()
    val profile by account.profile.collectAsState()
    var nick by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var showPwd by remember { mutableStateOf(false) }
    var newPwd by remember { mutableStateOf("") }

    LaunchedEffect(profile) {
        nick = profile?.nick ?: ""
        username = profile?.username ?: ""
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)) {
        TopBar("Профиль", onBack = onBack)
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarView(profile?.photo ?: user?.photoUrl?.toString().orEmpty(), 56)
                Spacer(Modifier.size(12.dp))
                Column {
                    Text(
                        profile?.nick?.ifEmpty { null } ?: user?.displayName ?: user?.email?.substringBefore("@") ?: "Гость",
                        color = DuoColors.Text, fontWeight = FontWeight.Bold, fontSize = 18.sp
                    )
                    Text(
                        if (user != null) user?.email ?: "Аккаунт" else "Без входа",
                        color = DuoColors.Muted, fontSize = 13.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        SectionTitle("Ник")
        DuoTextField(nick, { nick = it }, "Ваш ник (виден в комнате)", Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        SectionTitle("Юзернейм (для поиска в друзьях)")
        DuoTextField(username, { username = it.trimStart('@') }, "@username", Modifier.fillMaxWidth())
        ErrorText(error)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccentButton("Сохранить", Modifier.weight(1f), enabled = !busy) {
                if (user == null) { error = "Войдите в аккаунт, чтобы сохранить профиль"; return@AccentButton }
                if (nick.isBlank()) { error = "Введите ник"; return@AccentButton }
                busy = true; error = ""
                scope.launch {
                    runCatching {
                        account.saveProfile(mapOf("nick" to nick.trim(), "username" to username.trim()))
                        account.updateAuthNick(nick.trim())
                    }.onSuccess { error = "Сохранено" }
                        .onFailure { error = (it.message ?: "Не удалось сохранить") }
                    busy = false
                }
            }
            GhostButton("Настройка", Modifier.weight(1f)) { onOpenSettings() }
        }
        Spacer(Modifier.height(8.dp))
        if (user == null) {
            AccentButton("Войти в аккаунт", Modifier.fillMaxWidth()) { onOpenAuth() }
        } else {
            if (!user!!.isEmailVerified) {
                GhostButton("Подтвердить почту", Modifier.fillMaxWidth()) {
                    scope.launch {
                        runCatching { account.sendEmailVerification() }
                            .onSuccess { Toast.makeText(ctx, "Письмо отправлено на ${user?.email}", Toast.LENGTH_SHORT).show() }
                            .onFailure { error = "Не удалось отправить письмо" }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            GhostButton("Сменить пароль", Modifier.fillMaxWidth()) { showPwd = !showPwd; error = "" }
            if (showPwd) {
                DuoTextField(newPwd, { newPwd = it }, "Новый пароль (минимум 6 символов)", Modifier.fillMaxWidth(), password = true)
                AccentButton("Применить пароль", Modifier.fillMaxWidth(), enabled = !busy) {
                    if (newPwd.length < 6) { error = "Пароль слишком короткий"; return@AccentButton }
                    busy = true
                    scope.launch {
                        runCatching { account.changePassword(newPwd) }
                            .onSuccess { error = "Пароль изменён"; newPwd = ""; showPwd = false }
                            .onFailure { error = AccountRepository.authErrorText(it.message, "Не удалось сменить пароль") }
                        busy = false
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            GhostButton("Выйти из аккаунта", Modifier.fillMaxWidth()) {
                account.signOut()
            }
        }
        }
    }
}

@Composable
fun SettingsScreen(
    account: AccountRepository,
    onBack: () -> Unit,
    onOpenAuth: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val user by account.user.collectAsState()
    val profile by account.profile.collectAsState()
    var nick by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(0) }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching {
                val dataUrl = withContextIO { avatarDataUrl(ctx, uri) }
                if (dataUrl != null) {
                    account.saveAvatar(dataUrl)
                    error = "Фото обновлено"
                } else {
                    error = "Не удалось обновить фото"
                }
            }.onFailure { error = "Не удалось обновить фото" }
        }
    }

    LaunchedEffect(profile) {
        nick = profile?.nick ?: ""
        username = profile?.username ?: ""
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GhostButton("←") { onBack() }
                Text("НАСТРОЙКА", color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
            }
            Spacer(Modifier.height(8.dp))
            // Вкладки в стиле хаба
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ПРОФИЛЬ", "АККАУНТ").forEachIndexed { i, label ->
                    Box(
                        modifier = Modifier
                            .duoGlass(RoundedCornerShape(12.dp), DuoGlassChipStyle)
                            .background(if (tab == i) Color(0x22FFFFFF) else Color.Transparent)
                            .clickable { tab = i }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) { Text(label, color = if (tab == i) Color.White else DuoColors.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier.fillMaxSize()
                    .duoGlass(RoundedCornerShape(18.dp), DuoGlassPanelStyle)
                    .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(18.dp))
                    .padding(14.dp)
            ) {
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    if (tab == 0) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(modifier = Modifier.clickable { if (user != null) pickImage.launch("image/*") }) {
                                AvatarView(profile?.photo ?: user?.photoUrl?.toString().orEmpty(), 72)
                            }
                            Column {
                                Text("Нажмите на фото, чтобы сменить", color = DuoColors.Muted, fontSize = 11.sp)
                                Text(user?.email ?: "Без входа", color = Color.White, fontSize = 13.sp)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Ник (имя в комнате)", color = Color.White, fontSize = 13.sp, modifier = Modifier.width(190.dp))
                            DuoTextField(nick, { nick = it }, "Ваш ник", Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Юзернейм (поиск друзей)", color = Color.White, fontSize = 13.sp, modifier = Modifier.width(190.dp))
                            DuoTextField(username, { username = it.trimStart('@') }, "username", Modifier.weight(1f))
                        }
                        ErrorText(error)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AccentButton("Сохранить", Modifier.weight(1f), enabled = !busy) {
                                if (user == null) { error = "Войдите в аккаунт"; return@AccentButton }
                                if (nick.isBlank()) { error = "Введите ник"; return@AccentButton }
                                busy = true
                                scope.launch {
                                    runCatching {
                                        account.saveProfile(mapOf("nick" to nick.trim(), "username" to username.trim()))
                                    }.onSuccess { error = "Сохранено" }
                                        .onFailure { error = (it.message ?: "Не удалось сохранить") }
                                    busy = false
                                }
                            }
                            GhostButton("Убрать фото", Modifier.weight(1f)) {
                                if (user == null) { error = "Войдите в аккаунт"; return@GhostButton }
                                scope.launch {
                                    runCatching { account.clearAvatar() }
                                        .onSuccess { error = "Фото убрано" }
                                        .onFailure { error = "Не удалось" }
                                }
                            }
                        }
                    } else {
                        if (user == null) {
                            Text("Войдите в аккаунт", color = DuoColors.Muted)
                            Spacer(Modifier.height(8.dp))
                            AccentButton("Войти или создать аккаунт", Modifier.fillMaxWidth()) { onOpenAuth() }
                            Spacer(Modifier.height(8.dp))
                            GoogleSignInButton(
                                account = account,
                                enabled = !busy,
                                onBusy = { b, msg -> busy = b; error = msg },
                                onSuccess = { error = "Вход через Google выполнен" }
                            )
                            ErrorText(error)
                        } else {
                            if (!user!!.isEmailVerified) {
                                AccentButton("Подтвердить почту", Modifier.fillMaxWidth()) {
                                    scope.launch {
                                        runCatching { account.sendEmailVerification() }
                                            .onSuccess { error = "Письмо отправлено на ${user?.email}" }
                                            .onFailure { error = "Не удалось отправить письмо" }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                            GhostButton("Выйти из аккаунта", Modifier.fillMaxWidth()) { account.signOut() }
                        }
                    }
                }
            }
        }
    }
}

private fun avatarDataUrl(ctx: android.content.Context, uri: android.net.Uri): String? {
    val input = ctx.contentResolver.openInputStream(uri) ?: return null
    val bmp = BitmapFactory.decodeStream(input) ?: return null
    input.close()
    val size = 128
    val scaled = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(scaled)
    canvas.drawColor(android.graphics.Color.rgb(18, 16, 28))
    val scale = maxOf(size.toFloat() / bmp.width, size.toFloat() / bmp.height)
    val w = bmp.width * scale
    val h = bmp.height * scale
    val left = (size - w) / 2f
    val top = (size - h) / 2f
    canvas.drawBitmap(bmp, null, android.graphics.RectF(left, top, left + w, top + h), android.graphics.Paint().apply { isFilterBitmap = true })
    val out = ByteArrayOutputStream()
    scaled.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, out)
    val b64 = JBase64.getEncoder().encodeToString(out.toByteArray())
    return "data:image/jpeg;base64,$b64"
}

private suspend fun withContextIO(block: () -> String?): String? =
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { block() }
