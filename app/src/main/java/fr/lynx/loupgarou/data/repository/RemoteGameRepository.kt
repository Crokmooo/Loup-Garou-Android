package fr.lynx.loupgarou.data.repository

import com.google.gson.Gson
import fr.lynx.loupgarou.data.GameRepository
import fr.lynx.loupgarou.data.ProfilRepository
import fr.lynx.loupgarou.data.network.GameApiService
import fr.lynx.loupgarou.data.network.GameSocket
import fr.lynx.loupgarou.data.network.SocketFrame
import fr.lynx.loupgarou.data.network.apiCall
import fr.lynx.loupgarou.data.network.bearer
import fr.lynx.loupgarou.data.network.dto.BotsRequest
import fr.lynx.loupgarou.data.network.dto.CreateRoomRequest
import fr.lynx.loupgarou.data.network.dto.JoinRoomRequest
import fr.lynx.loupgarou.data.network.dto.SessionDto
import fr.lynx.loupgarou.data.network.dto.SocketMessageDto
import fr.lynx.loupgarou.data.network.dto.toDomainOrNull
import fr.lynx.loupgarou.data.network.dto.toDto
import fr.lynx.loupgarou.data.network.dto.toMessage
import fr.lynx.loupgarou.data.network.orThrow
import fr.lynx.loupgarou.di.ApplicationScope
import fr.lynx.loupgarou.domain.Clock
import fr.lynx.loupgarou.domain.model.ConnectionStatus
import fr.lynx.loupgarou.domain.model.GameError
import fr.lynx.loupgarou.domain.model.GameEvent
import fr.lynx.loupgarou.domain.model.GameException
import fr.lynx.loupgarou.domain.model.GameState
import fr.lynx.loupgarou.domain.model.PlayerAction
import fr.lynx.loupgarou.domain.model.Profil
import fr.lynx.loupgarou.domain.model.RoomSettings
import fr.lynx.loupgarou.domain.model.Session
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RemoteGameRepository @Inject constructor(
    private val api: GameApiService,
    private val socket: GameSocket,
    private val profilRepository: ProfilRepository,
    private val gson: Gson,
    private val clock: Clock,
    @param:ApplicationScope private val scope: CoroutineScope,
) : GameRepository {

    private val _session = MutableStateFlow<Session?>(null)
    override val session: StateFlow<Session?> = _session.asStateFlow()

    private val _state = MutableStateFlow<GameState?>(null)
    override val state: StateFlow<GameState?> = _state.asStateFlow()

    private val _connection = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    override val connection: StateFlow<ConnectionStatus> = _connection.asStateFlow()

    private val _events = MutableSharedFlow<GameEvent>(extraBufferCapacity = 8)
    override val events: Flow<GameEvent> = _events.asSharedFlow()

    private var connectionJob: Job? = null

    override suspend fun createRoom(profil: Profil, settings: RoomSettings): Result<Session> =
        apiCall(gson) {
            api.createRoom(CreateRoomRequest(profil.pseudo, profil.avatar.url, settings.toDto())).requireSession()
        }.onSuccess { open(it) }

    override suspend fun joinRoom(code: String, profil: Profil): Result<Session> =
        apiCall(gson) {
            api.joinRoom(code.uppercase(), JoinRoomRequest(profil.pseudo, profil.avatar.url)).requireSession()
        }.onSuccess { open(it) }

    override suspend fun resumeSession(): Result<Session?> {
        _session.value?.let { return Result.success(it) }
        val saved = profilRepository.activeSession() ?: return Result.success(null)
        return apiCall(gson) { api.session(saved.roomCode, bearer(saved.token)) }
            .map { saved }
            .onSuccess { open(it) }
            .recoverCatching { error ->
                val gameError = (error as? GameException)?.error
                if (gameError == GameError.ROOM_NOT_FOUND || gameError == GameError.UNAUTHORIZED) {
                    // La room n'existe plus : on oublie la session au lieu de boucler.
                    profilRepository.clearSession()
                    null
                } else {
                    throw error
                }
            }
    }

    override suspend fun startGame(): Result<Unit> = withSession { session ->
        api.startGame(session.roomCode, bearer(session.token)).orThrow()
    }

    override suspend fun addBots(count: Int): Result<Unit> = withSession { session ->
        api.addBots(session.roomCode, bearer(session.token), BotsRequest(count)).orThrow()
    }

    override suspend fun leaveRoom() {
        val session = _session.value ?: profilRepository.activeSession()
        closeSession()
        profilRepository.clearSession()
        if (session != null) {
            // Si le réseau ne répond pas, le serveur nous considérera simplement déconnecté.
            apiCall(gson) { api.leaveRoom(session.roomCode, bearer(session.token)).orThrow() }
        }
    }

    override fun send(action: PlayerAction) {
        val sent = socket.send(gson.toJson(action.toMessage()))
        if (!sent) _events.tryEmit(GameEvent.ActionRejected(GameError.NETWORK))
    }

    // ------------------------------------------------------------ connexion temps réel

    private suspend fun open(session: Session) {
        profilRepository.saveSession(session)
        _state.value = null
        _session.value = session
        connect(session)
    }

    private fun connect(session: Session) {
        connectionJob?.cancel()
        connectionJob = scope.launch {
            var attempt = 0
            while (isActive && _session.value == session) {
                _connection.value = ConnectionStatus.CONNECTING
                var sessionOver = false
                socket.connect(session).collect { frame ->
                    when (frame) {
                        SocketFrame.Opened -> {
                            _connection.value = ConnectionStatus.CONNECTED
                            attempt = 0
                        }
                        is SocketFrame.Message -> if (handleMessage(frame.text)) sessionOver = true
                        is SocketFrame.Failed -> if (frame.httpCode == HTTP_UNAUTHORIZED) {
                            endSession(GameEvent.RoomClosed)
                            sessionOver = true
                        }
                        is SocketFrame.Closed -> Unit
                    }
                }
                _connection.value = ConnectionStatus.DISCONNECTED
                if (sessionOver) break
                // Reconnexion automatique avec un délai croissant (1 s, 2 s, 4 s… 10 s max).
                attempt++
                delay(minOf(MAX_BACKOFF_MS, BASE_BACKOFF_MS shl minOf(attempt - 1, 4)))
            }
        }
    }

    /** Retourne true si le message met fin à la session (exclusion, room fermée). */
    private fun handleMessage(text: String): Boolean {
        val message = runCatching { gson.fromJson(text, SocketMessageDto::class.java) }.getOrNull() ?: return false
        when (message.type) {
            "STATE" -> message.state?.toDomainOrNull(clock.elapsedRealtime())?.let { _state.value = it }
            "ERROR" -> _events.tryEmit(GameEvent.ActionRejected(GameError.fromCode(message.error)))
            "KICKED" -> {
                endSession(GameEvent.Kicked)
                return true
            }
            "ROOM_CLOSED" -> {
                endSession(GameEvent.RoomClosed)
                return true
            }
        }
        return false
    }

    private fun endSession(event: GameEvent) {
        _session.value = null
        _state.value = null
        _events.tryEmit(event)
        scope.launch { profilRepository.clearSession() }
    }

    private fun closeSession() {
        _session.value = null
        _state.value = null
        connectionJob?.cancel()
        connectionJob = null
        _connection.value = ConnectionStatus.DISCONNECTED
    }

    private suspend fun withSession(block: suspend (Session) -> Unit): Result<Unit> {
        val session = _session.value ?: return Result.failure(GameException(GameError.UNAUTHORIZED))
        return apiCall(gson) { block(session) }
    }

    private fun SessionDto.requireSession(): Session =
        toDomainOrNull() ?: throw GameException(GameError.SERVER)

    private companion object {
        const val HTTP_UNAUTHORIZED = 401
        const val BASE_BACKOFF_MS = 1_000L
        const val MAX_BACKOFF_MS = 10_000L
    }
}
