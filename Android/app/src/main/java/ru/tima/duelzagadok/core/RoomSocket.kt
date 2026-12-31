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
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * WebSocket-транспорт комнат: тот же протокол, что у веб-версии
 * (сервер riddle-duel.onrender.com): query room/nick/clientId/role,
 * типы ping/pong, join, state/action, payload.kind = hello|menu|riddle|chk|words|tod|watch|intent|nav.
 */
class RoomSocket(
    private val scope: CoroutineScope,
    private val clientId: String = "c_" + UUID.randomUUID().toString().replace("-", "").take(8)
) {
    data class Incoming(
        val type: String,
        val roomKey: String,
        val senderId: String,
        val payload: JsonObject,
        val raw: JsonObject
    )

    private val http = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private var socket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var watchdogJob: Job? = null
    private var resyncJob: Job? = null
    private var key: String = ""
    private var role: Int = 0
    private var nick: String = ""
    private var closeIntended = false
    private var retry = 0

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected

    private val _messages = MutableSharedFlow<Incoming>(extraBufferCapacity = 256)
    val messages: SharedFlow<Incoming> = _messages

    var onConnected: (() -> Unit)? = null
    var onDisconnected: (() -> Unit)? = null
    var onError: ((String) -> Unit)? = null
    var onResync: (() -> Unit)? = null

    val currentKey: String get() = key
    val currentRole: Int get() = role

    fun connect(roomKey: String, role: Int, nick: String) {
        closeIntended = true
        reconnectJob?.cancel()
        watchdogJob?.cancel()
        resyncJob?.cancel()
        socket?.close(1000, "reconnect")
        socket = null
        _connected.value = false

        this.key = roomKey
        this.role = if (role == 1) 1 else 0
        this.nick = nick.take(24)
        this.closeIntended = false
        this.retry = 0
        open()
    }

    private fun open() {
        val url = "$WS_ENDPOINT/?room=${encodeUrl(key)}&nick=${encodeUrl(nick.ifEmpty { "Игрок" })}" +
            "&clientId=${encodeUrl(clientId)}&role=$role"
        val req = Request.Builder().url(url).build()
        val ws = http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (socket !== webSocket) return
                _connected.value = true
                retry = 0
                onConnected?.invoke()
                sendState("hello", extra = mapOf("nick" to JsonPrimitive(nick.ifEmpty { "Игрок" }), "role" to JsonPrimitive(role)))
                startResync()
                startWatchdog()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (socket !== webSocket) return
                handle(text)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (socket === webSocket) onLost()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (socket !== webSocket) return
                onError?.invoke(t.message ?: "connection error")
                onLost()
            }
        })
        socket = ws
    }

    private fun onLost() {
        if (_connected.value) onDisconnected?.invoke()
        _connected.value = false
        if (closeIntended) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(1800)
            if (!closeIntended && key.isNotEmpty()) open()
        }
    }

    private fun startWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = scope.launch {
            while (!closeIntended && key.isNotEmpty()) {
                delay(15000)
                if (_connected.value) {
                    // принудительный ping приложения, чтобы не упустить обрыв
                    sendRaw(buildJsonObject { put("v", 1); put("type", "ping") })
                }
            }
        }
    }

    private fun startResync() {
        resyncJob?.cancel()
        resyncJob = scope.launch {
            while (!closeIntended && key.isNotEmpty()) {
                delay(2500)
                if (_connected.value && role == 0) onResync?.invoke()
            }
        }
    }

    private fun handle(text: String) {
        val obj = try { DuoJson.parseToJsonElement(text) as? JsonObject } catch (e: Exception) { null } ?: return
        val type = obj.str("type")
        val payload = obj.objOrNull("payload") ?: JsonObject(emptyMap())
        if (type == "ping") {
            sendRaw(buildJsonObject { put("v", 1); put("type", "pong") })
            return
        }
        if (type == "error") {
            onError?.invoke(payload.str("message", "Ошибка комнаты"))
            return
        }
        if (type == "join" || type == "state" || type == "action") {
            scope.launch {
                _messages.emit(
                    Incoming(
                        type = type,
                        roomKey = obj.str("roomKey", key),
                        senderId = obj.str("senderId"),
                        payload = payload,
                        raw = obj
                    )
                )
            }
        }
    }

    /** Отправка state-сообщения хоста. kind: hello|menu|riddle|chk|words|tod|watch */
    fun sendState(kind: String, extra: Map<String, kotlinx.serialization.json.JsonElement> = emptyMap()) {
        val payload = buildJsonObject {
            put("kind", kind)
            for ((k, v) in extra) put(k, v)
        }
        sendEnvelope(if (kind == "chat") "action" else "state", payload)
    }

    /** Намерение гостя к хосту. */
    fun sendIntent(action: String, data: JsonObject = JsonObject(emptyMap())) {
        val payload = buildJsonObject {
            put("kind", "intent")
            put("action", action)
            put("data", data)
        }
        sendEnvelope("state", payload)
    }

    /** Навигация от хоста к гостю. */
    fun sendNav(screen: String) {
        val payload = buildJsonObject {
            put("kind", "nav")
            put("screen", screen)
        }
        sendEnvelope("state", payload)
    }

    private fun sendEnvelope(type: String, payload: JsonObject) {
        sendRaw(buildJsonObject {
            put("v", 1)
            put("type", type)
            put("roomKey", key)
            put("payload", payload)
        })
    }

    private fun sendRaw(obj: JsonObject) {
        val ws = socket ?: return
        try { ws.send(DuoJson.encodeToString(JsonObject.serializer(), obj)) } catch (_: Exception) {}
    }

    fun disconnect() {
        closeIntended = true
        reconnectJob?.cancel()
        watchdogJob?.cancel()
        resyncJob?.cancel()
        socket?.close(1000, "bye")
        socket = null
        _connected.value = false
        key = ""
    }

    companion object {
        const val HTTP_ENDPOINT = "https://riddle-duel.onrender.com"
        const val WS_ENDPOINT = "wss://riddle-duel.onrender.com"
        private fun encodeUrl(s: String): String = java.net.URLEncoder.encode(s, "UTF-8")
    }
}
