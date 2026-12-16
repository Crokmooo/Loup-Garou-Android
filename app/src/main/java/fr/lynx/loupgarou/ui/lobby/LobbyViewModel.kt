package fr.lynx.loupgarou.ui.lobby

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import fr.lynx.loupgarou.R
import fr.lynx.loupgarou.domain.model.ConnectionStatus
import fr.lynx.loupgarou.domain.model.GameState
import fr.lynx.loupgarou.domain.model.PlayerAction
import fr.lynx.loupgarou.domain.usecase.AddBotsUseCase
import fr.lynx.loupgarou.domain.usecase.LeaveRoomUseCase
import fr.lynx.loupgarou.domain.usecase.ObserveConnectionUseCase
import fr.lynx.loupgarou.domain.usecase.ObserveGameStateUseCase
import fr.lynx.loupgarou.domain.usecase.SendActionUseCase
import fr.lynx.loupgarou.domain.usecase.StartGameUseCase
import fr.lynx.loupgarou.ui.common.UiText
import fr.lynx.loupgarou.ui.common.formatDuration
import fr.lynx.loupgarou.ui.common.plural
import fr.lynx.loupgarou.ui.common.summary
import fr.lynx.loupgarou.ui.common.text
import fr.lynx.loupgarou.ui.common.toMessage
import fr.lynx.loupgarou.ui.components.PlayerCell
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LobbyUiState(
    val loading: Boolean = true,
    val roomCode: String = "",
    val players: List<PlayerCell> = emptyList(),
    val playerCount: Int = 0,
    val maxPlayers: Int = 0,
    val compositionSummary: UiText? = null,
    val durationsSummary: UiText? = null,
    val isHost: Boolean = false,
    val iAmReady: Boolean = false,
    val canStart: Boolean = false,
    val hint: UiText? = null,
    val canAddBot: Boolean = false,
    val starting: Boolean = false,
    val error: UiText? = null,
    val reconnecting: Boolean = false,
)

/** Transformation état serveur -> état d'écran (pure, testée unitairement). */
fun GameState.toLobbyUiState(connection: ConnectionStatus): LobbyUiState {
    val others = players.filter { it.id != hostId }
    val missing = (minPlayers - players.size).coerceAtLeast(0)
    val allReady = others.all { it.ready }
    val canStart = me.isHost && missing == 0 && allReady
    val hint = when {
        missing > 0 -> plural(R.plurals.lobby_hint_missing, missing)
        !allReady -> text(R.string.lobby_hint_waiting_ready)
        !me.isHost -> text(R.string.lobby_hint_host_will_start)
        else -> null
    }
    return LobbyUiState(
        loading = false,
        roomCode = roomCode,
        players = players.map { player ->
            PlayerCell(
                id = player.id,
                name = player.name,
                isMe = player.id == me.id,
                avatarUrl = player.avatarUrl,
                caption = when {
                    player.isHost -> text(R.string.lobby_caption_host)
                    !player.connected -> text(R.string.lobby_caption_offline)
                    player.ready -> text(R.string.lobby_caption_ready)
                    else -> text(R.string.lobby_caption_not_ready)
                },
                // L'hôte peut exclure les autres (appui long).
                selectable = false,
                dimmed = !player.connected,
            )
        },
        playerCount = players.size,
        maxPlayers = settings.maxPlayers,
        compositionSummary = settings.composition.summary(),
        durationsSummary = text(
            R.string.lobby_durations,
            formatDuration(settings.nightSeconds.toLong()),
            formatDuration(settings.debateSeconds.toLong()),
            formatDuration(settings.voteSeconds.toLong()),
        ),
        isHost = me.isHost,
        iAmReady = player(me.id)?.ready ?: false,
        canStart = canStart,
        hint = hint,
        canAddBot = me.isHost && players.size < settings.maxPlayers,
        reconnecting = connection != ConnectionStatus.CONNECTED,
    )
}

interface LobbyActions {
    fun toggleReady() {}
    fun start() {}
    fun kick(playerId: String) {}
    fun addBot() {}
    fun leave() {}
    fun dismissError() {}
}

sealed interface LobbyEvent {
    data object Left : LobbyEvent
}

@HiltViewModel
class LobbyViewModel @Inject constructor(
    observeGameStateUseCase: ObserveGameStateUseCase,
    observeConnectionUseCase: ObserveConnectionUseCase,
    private val sendActionUseCase: SendActionUseCase,
    private val startGameUseCase: StartGameUseCase,
    private val addBotsUseCase: AddBotsUseCase,
    private val leaveRoomUseCase: LeaveRoomUseCase,
) : ViewModel(), LobbyActions {

    private val gameState = observeGameStateUseCase()
    private val local = MutableStateFlow(LocalState())

    private data class LocalState(val starting: Boolean = false, val error: UiText? = null)

    val state: StateFlow<LobbyUiState> =
        combine(gameState, observeConnectionUseCase(), local) { game, connection, local ->
            val base = game?.toLobbyUiState(connection) ?: LobbyUiState(reconnecting = connection != ConnectionStatus.CONNECTED)
            base.copy(starting = local.starting, error = local.error)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LobbyUiState())

    private val _events = Channel<LobbyEvent>(Channel.BUFFERED)
    val events: Flow<LobbyEvent> = _events.receiveAsFlow()

    override fun toggleReady() {
        val game = gameState.value ?: return
        val ready = game.player(game.me.id)?.ready ?: false
        sendActionUseCase(PlayerAction.SetReady(!ready))
    }

    override fun start() {
        viewModelScope.launch {
            local.update { it.copy(starting = true, error = null) }
            val result = startGameUseCase()
            local.update { it.copy(starting = false, error = result.exceptionOrNull()?.toMessage()) }
        }
    }

    override fun kick(playerId: String) = sendActionUseCase(PlayerAction.Kick(playerId))

    override fun addBot() {
        viewModelScope.launch {
            addBotsUseCase(1).onFailure { error -> local.update { it.copy(error = error.toMessage()) } }
        }
    }

    override fun leave() {
        viewModelScope.launch {
            leaveRoomUseCase()
            _events.send(LobbyEvent.Left)
        }
    }

    override fun dismissError() = local.update { it.copy(error = null) }
}
