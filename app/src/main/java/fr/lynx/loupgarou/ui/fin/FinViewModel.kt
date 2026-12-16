package fr.lynx.loupgarou.ui.fin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import fr.lynx.loupgarou.R
import fr.lynx.loupgarou.domain.model.DeathCause
import fr.lynx.loupgarou.domain.model.GameState
import fr.lynx.loupgarou.domain.model.PlayerAction
import fr.lynx.loupgarou.domain.model.RoomStatus
import fr.lynx.loupgarou.domain.usecase.LeaveRoomUseCase
import fr.lynx.loupgarou.domain.usecase.ObserveGameStateUseCase
import fr.lynx.loupgarou.domain.usecase.RecordFinishedGameUseCase
import fr.lynx.loupgarou.domain.usecase.SendActionUseCase
import fr.lynx.loupgarou.ui.common.UiText
import fr.lynx.loupgarou.ui.common.label
import fr.lynx.loupgarou.ui.common.labelRes
import fr.lynx.loupgarou.ui.common.nameOf
import fr.lynx.loupgarou.ui.common.plural
import fr.lynx.loupgarou.ui.common.text
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FinPlayerRow(val id: String, val text: UiText, val alive: Boolean, val isMe: Boolean)

data class FinUiState(
    val loading: Boolean = true,
    val title: UiText? = null,
    val subtitle: UiText? = null,
    val iWon: Boolean? = null,
    val rows: List<FinPlayerRow> = emptyList(),
    val summary: List<UiText> = emptyList(),
)

/** Transformation état serveur -> écran de fin : vainqueur, rôles révélés, résumé. */
fun GameState.toFinUiState(): FinUiState {
    val won = iWon
    val rows = players
        .sortedWith(compareByDescending<fr.lynx.loupgarou.domain.model.Player> { it.alive }.thenBy { it.name })
        .map { p ->
            FinPlayerRow(
                id = p.id,
                text = text(
                    R.string.fin_row,
                    p.name,
                    p.role?.label ?: text(R.string.common_unknown),
                    text(if (p.alive) R.string.fin_alive else R.string.fin_eliminated),
                ),
                alive = p.alive,
                isMe = p.id == me.id,
            )
        }
    val eliminations = deaths.map { death ->
        val moment = when (death.cause) {
            DeathCause.DEVOURED, DeathCause.POISONED -> text(R.string.fin_night, death.day)
            else -> text(R.string.fin_day, death.day)
        }
        text(
            R.string.fin_elimination,
            moment,
            nameOf(death.playerId),
            death.role?.label ?: text(R.string.common_unknown),
            text(death.cause.labelRes),
        )
    }
    val nights = day
    val summary = listOf(
        UiText.Joined(listOf(plural(R.plurals.fin_nights, nights), plural(R.plurals.fin_votes, votes.size))),
    ) + eliminations
    return FinUiState(
        loading = false,
        title = when (won) {
            true -> text(R.string.fin_victory)
            false -> text(R.string.fin_defeat)
            null -> text(R.string.fin_ended)
        },
        subtitle = winner?.let { text(it.labelRes) },
        iWon = won,
        rows = rows,
        summary = summary,
    )
}

interface FinActions {
    fun replay() {}
    fun backHome() {}
}

sealed interface FinEvent {
    data object BackHome : FinEvent
}

@HiltViewModel
class FinViewModel @Inject constructor(
    observeGameStateUseCase: ObserveGameStateUseCase,
    private val recordFinishedGameUseCase: RecordFinishedGameUseCase,
    private val sendActionUseCase: SendActionUseCase,
    private val leaveRoomUseCase: LeaveRoomUseCase,
) : ViewModel(), FinActions {

    private val gameState = observeGameStateUseCase()

    val state: StateFlow<FinUiState> = gameState
        .filterNotNull()
        .filter { it.status == RoomStatus.ENDED }
        .map { it.toFinUiState() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FinUiState())

    private val _events = Channel<FinEvent>(Channel.BUFFERED)
    val events: Flow<FinEvent> = _events.receiveAsFlow()

    init {
        // La partie est enregistrée dans l'historique local (une seule fois par partie).
        viewModelScope.launch {
            gameState
                .filterNotNull()
                .filter { it.status == RoomStatus.ENDED }
                .distinctUntilChangedBy { it.gameId }
                .collect { recordFinishedGameUseCase(it) }
        }
    }

    /** Rejouer : le serveur ramène toute la room au lobby, la navigation suit. */
    override fun replay() = sendActionUseCase(PlayerAction.Restart)

    override fun backHome() {
        viewModelScope.launch {
            leaveRoomUseCase()
            _events.send(FinEvent.BackHome)
        }
    }
}
