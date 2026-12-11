package fr.lynx.loupgarou.util

import fr.lynx.loupgarou.data.GameRepository
import fr.lynx.loupgarou.domain.model.ConnectionStatus
import fr.lynx.loupgarou.domain.model.GameEvent
import fr.lynx.loupgarou.domain.model.GameState
import fr.lynx.loupgarou.domain.model.PlayerAction
import fr.lynx.loupgarou.domain.model.Profil
import fr.lynx.loupgarou.domain.model.RoomSettings
import fr.lynx.loupgarou.domain.model.Session
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

/** Faux serveur de jeu en mémoire pour tester les ViewModels. */
class FakeGameRepository : GameRepository {
    override val session = MutableStateFlow<Session?>(null)
    override val state = MutableStateFlow<GameState?>(null)
    override val connection = MutableStateFlow(ConnectionStatus.CONNECTED)
    override val events = MutableSharedFlow<GameEvent>(extraBufferCapacity = 8)

    val sent = mutableListOf<PlayerAction>()
    var createResult: Result<Session> = Result.success(SESSION)
    var joinResult: Result<Session> = Result.success(SESSION)
    var resumeResult: Result<Session?> = Result.success(null)
    var startResult: Result<Unit> = Result.success(Unit)
    var joinedCode: String? = null
    var createdWith: RoomSettings? = null
    var left = false
    var botsAdded = 0

    override suspend fun createRoom(profil: Profil, settings: RoomSettings) = createResult.also { createdWith = settings }
    override suspend fun joinRoom(code: String, profil: Profil) = joinResult.also { joinedCode = code }
    override suspend fun resumeSession() = resumeResult
    override suspend fun startGame() = startResult
    override suspend fun addBots(count: Int): Result<Unit> = Result.success(Unit).also { botsAdded += count }
    override suspend fun leaveRoom() {
        left = true
        state.value = null
    }
    override fun send(action: PlayerAction) {
        sent += action
    }

    companion object {
        val SESSION = Session("K7P2Q", "me", "token")
    }
}
