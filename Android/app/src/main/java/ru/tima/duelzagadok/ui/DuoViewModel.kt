package ru.tima.duelzagadok.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import ru.tima.duelzagadok.core.AccountRepository
import ru.tima.duelzagadok.core.FriendItem
import ru.tima.duelzagadok.core.FriendsRepository
import ru.tima.duelzagadok.core.GameController
import ru.tima.duelzagadok.core.RoomStore

class DuoViewModel(app: Application) : AndroidViewModel(app) {
    val account = AccountRepository(app)
    val friends = FriendsRepository(app)
    val store = RoomStore(app)
    val controller = GameController(app, store)

    val screen = androidx.compose.runtime.mutableStateOf(DuoScreen.Home)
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
                    e == "screenHome" || e == "screenMenu" -> screen.value = DuoScreen.Home
                    e.startsWith("screen") -> {
                        val target = DuoScreen.entries.firstOrNull { it.name.lowercase() == e.removePrefix("screen").lowercase() }
                        if (target != null) screen.value = target
                    }
                    e == "hostMenu" -> screen.value = DuoScreen.Home
                    e.startsWith("authNav:") -> {
                        val target = DuoScreen.entries.firstOrNull {
                            it.name.lowercase() == e.removePrefix("authNav:").removePrefix("screen").lowercase()
                        }
                        if (target != null) screen.value = target
                    }
                    e == "roomCreated" -> screen.value = DuoScreen.Menu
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

    override fun onCleared() {
        controller.cleanup()
        super.onCleared()
    }
}
