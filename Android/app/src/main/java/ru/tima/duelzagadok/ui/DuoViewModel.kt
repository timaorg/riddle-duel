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

    init {
        // восстанавливаем сессию комнаты
        val session = store.session()
        if (session != null && session.first.isNotEmpty()) {
            controller.myRole.value = session.second
            if (session.third.isNotEmpty()) controller.setNick(session.third)
            controller.sharedKey = session.first
            controller.currentKey = session.first
            controller.joinRoom(session.first, controller.myNick.value.ifEmpty { session.third.ifEmpty { "Игрок" } })
        }
        viewModelScope.launch {
            controller.events.collect { e ->
                when {
                    e.startsWith("screen") -> {
                        val target = DuoScreen.entries.firstOrNull { it.name.lowercase() == e.removePrefix("screen").lowercase() }
                        if (target != null) screen.value = target
                    }
                    e == "hostMenu" -> screen.value = DuoScreen.Menu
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
                }
            }
        }
    }

    override fun onCleared() {
        controller.cleanup()
        super.onCleared()
    }
}
