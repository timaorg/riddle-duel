package ru.tima.duelzagadok.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import kotlinx.coroutines.launch
import ru.tima.duelzagadok.core.AccountRepository
import ru.tima.duelzagadok.core.FriendItem
import ru.tima.duelzagadok.core.FriendsRepository
import ru.tima.duelzagadok.core.GameController
import ru.tima.duelzagadok.core.RoomStore

private fun Context.findActivity(): ComponentActivity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is ComponentActivity) return c
        c = c.baseContext
    }
    return null
}

class DuoViewModel(app: Application) : AndroidViewModel(app) {
    val account = AccountRepository(app)
    val friends = FriendsRepository(app)
    val store = RoomStore(app)
    val controller = GameController(app, store)

    val screen = androidx.compose.runtime.mutableStateOf(DuoScreen.Home)
    /** История переходов: системная кнопка «Назад» делает ровно один шаг назад. */
    private val history = ArrayDeque<DuoScreen>()
    val activeChatFriend = androidx.compose.runtime.mutableStateOf<FriendItem?>(null)
    /** Куда вернуться после окна выбора режима: главная или лобби. */
    val modeSelectReturn = androidx.compose.runtime.mutableStateOf(DuoScreen.Home)

    init {
        // восстанавливаем сессию комнаты
        val session = store.session()
        if (session != null && session.first.isNotEmpty() && !store.isRoomBanned(session.first)) {
            controller.restoreSession(session.first, session.second, session.third)
        }
        viewModelScope.launch {
            controller.events.collect { e ->
                when {
                    e == "screenHome" -> rootTo(DuoScreen.Home)
                    e == "screenMenu" -> rootTo(DuoScreen.Menu)
                    e.startsWith("screen") -> {
                        val target = DuoScreen.entries.firstOrNull { it.name.lowercase() == e.removePrefix("screen").lowercase() }
                        if (target != null) go(target)
                    }
                    e == "hostMenu" -> rootTo(DuoScreen.Home)
                    e.startsWith("authNav:") -> {
                        val target = DuoScreen.entries.firstOrNull {
                            it.name.lowercase() == e.removePrefix("authNav:").removePrefix("screen").lowercase()
                        }
                        if (target != null) go(target)
                    }
                    e == "roomCreated" -> go(DuoScreen.Menu)
                }
            }
        }
        viewModelScope.launch {
            account.user.collect { u ->
                if (u != null) {
                    account.refreshProfile()
                    val nick = account.profile.value?.nick.orEmpty()
                    if (nick.isNotEmpty() && controller.myNick.value.isEmpty()) controller.setNick(nick)
                    // Восстановление последней комнаты из аккаунта, если локальной нет.
                    if (controller.sharedKey.isEmpty()) {
                        val restored = controller.roomAccount.restoreSharedRoom()
                        if (restored != null && restored.key.isNotEmpty() && !store.isRoomBanned(restored.key)) {
                            controller.restoreSession(restored.key, 0, nick.ifEmpty { "Игрок" })
                        }
                    }
                }
            }
        }
    }

    /** Переход на экран с записью в историю (для кнопки «Назад»). */
    fun go(target: DuoScreen) {
        val current = screen.value
        if (current == target) return
        history.addLast(current)
        // не копим длинную историю
        while (history.size > 40) history.removeFirst()
        screen.value = target
    }

    /** Корень приложения без истории: сессия завершена/сброшена. */
    fun rootTo(target: DuoScreen) {
        history.clear()
        if (screen.value != target) screen.value = target
    }

    /** Один шаг назад по истории. false — истории нет (мы в корне). */
    fun back(): Boolean {
        if (history.isEmpty()) return false
        screen.value = history.removeLast()
        return true
    }

    /** Завершение работы приложения: сессия, музыка, сокет, процесс. */
    fun exitApp(context: android.content.Context) {
        runCatching { controller.leaveRoom() }
        runCatching { controller.cleanup() }
        val activity = context.findActivity()
        runCatching { activity?.finishAndRemoveTask() }
        runCatching { android.os.Process.killProcess(android.os.Process.myPid()) }
    }

    override fun onCleared() {
        controller.cleanup()
        super.onCleared()
    }
}
