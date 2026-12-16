package fr.lynx.loupgarou.ui.rooms

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import fr.lynx.loupgarou.R
import fr.lynx.loupgarou.domain.CompositionSuggester
import fr.lynx.loupgarou.domain.Validation
import fr.lynx.loupgarou.domain.model.RoleComposition
import fr.lynx.loupgarou.domain.model.RoomSettings
import fr.lynx.loupgarou.domain.model.Session
import fr.lynx.loupgarou.domain.usecase.CreateRoomUseCase
import fr.lynx.loupgarou.domain.usecase.JoinRoomUseCase
import fr.lynx.loupgarou.domain.usecase.ResumeSessionUseCase
import fr.lynx.loupgarou.ui.common.UiText
import fr.lynx.loupgarou.ui.common.isRetryable
import fr.lynx.loupgarou.ui.common.text
import fr.lynx.loupgarou.ui.common.toMessage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class RoomsTab { CREER, REJOINDRE }

data class RoomsUiState(
    val tab: RoomsTab = RoomsTab.CREER,
    val playerCount: Int = DEFAULT_PLAYERS,
    val composition: RoleComposition = CompositionSuggester.suggest(DEFAULT_PLAYERS),
    val nightSeconds: Int = 30,
    val debateSeconds: Int = 120,
    val voteSeconds: Int = 60,
    val code: String = "",
    val loading: Boolean = false,
    val resuming: Boolean = true,
    val error: UiText? = null,
    val canRetry: Boolean = false,
) {
    val compositionError: UiText?
        get() = CompositionSuggester.validate(composition, playerCount)?.toMessage()

    val isSuggestedComposition: Boolean
        get() = composition == CompositionSuggester.suggest(playerCount)

    val canCreate: Boolean get() = compositionError == null && !loading && !resuming
    val canJoin: Boolean get() = Validation.isValidRoomCode(code) && !loading && !resuming

    companion object {
        const val DEFAULT_PLAYERS = 8
    }
}

/** Actions de l'écran : les composables restent sans état et remontent tout ici. */
interface RoomsActions {
    fun selectTab(tab: RoomsTab) {}
    fun onPlayerCountChange(count: Int) {}
    fun changeWerewolves(delta: Int) {}
    fun toggleSeer() {}
    fun toggleWitch() {}
    fun toggleHunter() {}
    fun resetComposition() {}
    fun onNightSecondsChange(value: Int) {}
    fun onDebateSecondsChange(value: Int) {}
    fun onVoteSecondsChange(value: Int) {}
    fun onCodeChange(raw: String) {}
    fun create() {}
    fun join() {}
    fun retry() {}
}

sealed interface RoomsEvent {
    data object EnterRoom : RoomsEvent
}

@HiltViewModel
class RoomsViewModel @Inject constructor(
    private val createRoomUseCase: CreateRoomUseCase,
    private val joinRoomUseCase: JoinRoomUseCase,
    private val resumeSessionUseCase: ResumeSessionUseCase,
) : ViewModel(), RoomsActions {

    private val _state = MutableStateFlow(RoomsUiState())
    val state: StateFlow<RoomsUiState> = _state.asStateFlow()

    private val _events = Channel<RoomsEvent>(Channel.BUFFERED)
    val events: Flow<RoomsEvent> = _events.receiveAsFlow()

    /** Dernière opération réseau, rejouée par le bouton « Réessayer ». */
    private var lastAttempt: (() -> Unit)? = null

    init {
        resume()
    }

    /** Reconnexion automatique : si on avait quitté une partie en cours, on y retourne. */
    private fun resume() = attempt(::resume) {
        _state.update { it.copy(resuming = true) }
        resumeSessionUseCase()
            .onSuccess { session -> if (session != null) _events.send(RoomsEvent.EnterRoom) }
            .onFailure { showError(it) }
        _state.update { it.copy(resuming = false) }
    }

    override fun selectTab(tab: RoomsTab) = _state.update { it.copy(tab = tab, error = null, canRetry = false) }

    override fun onPlayerCountChange(count: Int) {
        val n = count.coerceIn(CompositionSuggester.MIN_PLAYERS, CompositionSuggester.MAX_PLAYERS)
        _state.update { it.copy(playerCount = n, composition = CompositionSuggester.suggest(n)) }
    }

    override fun changeWerewolves(delta: Int) = editComposition {
        it.copy(werewolves = (it.werewolves + delta).coerceAtLeast(1))
    }

    override fun toggleSeer() = editComposition { it.copy(seer = !it.seer) }
    override fun toggleWitch() = editComposition { it.copy(witch = !it.witch) }
    override fun toggleHunter() = editComposition { it.copy(hunter = !it.hunter) }

    override fun resetComposition() = _state.update { it.copy(composition = CompositionSuggester.suggest(it.playerCount)) }

    override fun onNightSecondsChange(value: Int) = _state.update { it.copy(nightSeconds = value) }
    override fun onDebateSecondsChange(value: Int) = _state.update { it.copy(debateSeconds = value) }
    override fun onVoteSecondsChange(value: Int) = _state.update { it.copy(voteSeconds = value) }

    override fun onCodeChange(raw: String) =
        _state.update { it.copy(code = Validation.normalizeRoomCode(raw), error = null, canRetry = false) }

    override fun create() {
        val current = _state.value
        if (!current.canCreate) return
        val settings = RoomSettings(
            maxPlayers = current.playerCount,
            composition = current.composition,
            nightSeconds = current.nightSeconds,
            debateSeconds = current.debateSeconds,
            voteSeconds = current.voteSeconds,
        )
        attempt(::create) { handle(createRoomUseCase(settings)) }
    }

    override fun join() {
        val current = _state.value
        if (!current.canJoin) return
        attempt(::join) { handle(joinRoomUseCase(current.code)) }
    }

    override fun retry() {
        _state.update { it.copy(error = null, canRetry = false) }
        lastAttempt?.invoke()
    }

    private suspend fun handle(result: Result<Session>) {
        result
            .onSuccess { _events.send(RoomsEvent.EnterRoom) }
            .onFailure { showError(it) }
    }

    private fun showError(error: Throwable) =
        _state.update { it.copy(error = error.toMessage(), canRetry = error.isRetryable) }

    private fun attempt(retry: () -> Unit, block: suspend () -> Unit) {
        lastAttempt = retry
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, canRetry = false) }
            block()
            _state.update { it.copy(loading = false) }
        }
    }

    private fun editComposition(transform: (RoleComposition) -> RoleComposition) = _state.update {
        it.copy(composition = CompositionSuggester.rebalance(transform(it.composition), it.playerCount))
    }
}

fun CompositionSuggester.CompositionError.toMessage(): UiText = when (this) {
    CompositionSuggester.CompositionError.NO_WEREWOLF -> text(R.string.composition_error_no_werewolf)
    CompositionSuggester.CompositionError.TOO_MANY_WEREWOLVES -> text(R.string.composition_error_too_many_werewolves)
    CompositionSuggester.CompositionError.TOO_MANY_ROLES -> text(R.string.composition_error_too_many_roles)
}
