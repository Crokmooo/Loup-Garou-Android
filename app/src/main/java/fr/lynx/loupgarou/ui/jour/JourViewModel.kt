package fr.lynx.loupgarou.ui.jour

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import fr.lynx.loupgarou.domain.Validation
import fr.lynx.loupgarou.domain.model.ActionKind
import fr.lynx.loupgarou.domain.model.GameState
import fr.lynx.loupgarou.domain.model.Phase
import fr.lynx.loupgarou.domain.model.PlayerAction
import fr.lynx.loupgarou.domain.usecase.LeaveRoomUseCase
import fr.lynx.loupgarou.domain.usecase.ObserveGameStateUseCase
import fr.lynx.loupgarou.domain.usecase.SendActionUseCase
import fr.lynx.loupgarou.ui.common.label
import fr.lynx.loupgarou.ui.common.withArticle
import fr.lynx.loupgarou.ui.components.ChatLine
import fr.lynx.loupgarou.ui.components.PlayerCell
import fr.lynx.loupgarou.ui.components.VoteEntry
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

enum class DayMode { ANNOUNCE, DEBATE, VOTE, RESULT, HUNTER_SHOOT, HUNTER_WAIT }

data class JourUiState(
    val loading: Boolean = true,
    val day: Int = 1,
    val narration: String = "",
    val deadline: Long? = null,
    val durationMs: Long = 0,
    val mode: DayMode = DayMode.ANNOUNCE,
    val announcements: List<String> = emptyList(),
    val cells: List<PlayerCell> = emptyList(),
    val voteEntries: List<VoteEntry> = emptyList(),
    val selectedId: String? = null,
    val myVoteName: String? = null,
    val confirmLabel: String? = null,
    val canConfirm: Boolean = false,
    val canSkipDebate: Boolean = false,
    val spectator: Boolean = false,
    val chatLines: List<ChatLine> = emptyList(),
    val canChat: Boolean = false,
    val chatHint: String? = null,
)

data class DaySelection(val stepKey: String = "", val targetId: String? = null)

private val GameState.stepKey: String get() = "$day-$phase-${voteCandidates.orEmpty().size}"

/** Transformation état serveur -> écran de jour (annonces, débat, vote en direct, chasseur). */
fun GameState.toJourUiState(selection: DaySelection): JourUiState {
    val local = if (selection.stepKey == stepKey) selection else DaySelection(stepKey)
    val mode = when (phase) {
        Phase.DAY_DEBATE -> DayMode.DEBATE
        Phase.DAY_VOTE -> DayMode.VOTE
        Phase.DAY_RESULT -> DayMode.RESULT
        Phase.HUNTER -> if (action?.kind == ActionKind.HUNTER_SHOOT) DayMode.HUNTER_SHOOT else DayMode.HUNTER_WAIT
        else -> DayMode.ANNOUNCE
    }
    val targets = action?.targets.orEmpty().toSet()
    val selectedName = player(local.targetId)?.name

    val announcements = deaths.filter { it.day == day }.map { death ->
        val name = player(death.playerId)?.name ?: "?"
        val role = death.role?.withArticle?.let { " C'était $it." }.orEmpty()
        "$name ${death.cause.label}.$role"
    }

    val cells = players.map { p ->
        PlayerCell(
            id = p.id,
            name = if (p.id == me.id) "${p.name} (toi)" else p.name,
            avatarUrl = p.avatarUrl,
            caption = if (!p.alive) "💀 ${p.role?.label.orEmpty()}" else null,
            selectable = mode == DayMode.HUNTER_SHOOT && p.id in targets,
            dimmed = !p.alive,
            danger = mode == DayMode.HUNTER_SHOOT,
        )
    }

    val voteEntries = if (mode == DayMode.VOTE) {
        val counts = dayVotes.groupingBy { it.targetId }.eachCount()
        val max = counts.values.maxOrNull() ?: 0
        val pool = voteCandidates ?: alivePlayers.map { it.id }
        pool.mapNotNull { player(it) }
            .map { p ->
                val votes = counts[p.id] ?: 0
                VoteEntry(
                    id = p.id,
                    name = if (p.id == me.id) "${p.name} (toi)" else p.name,
                    avatarUrl = p.avatarUrl,
                    votes = votes,
                    selectable = p.id in targets,
                    leading = max > 0 && votes == max,
                )
            }
            .sortedWith(compareByDescending<VoteEntry> { it.votes }.thenBy { it.name })
    } else emptyList()

    val (confirmLabel, canConfirm) = when (mode) {
        DayMode.VOTE -> if (action == null) null to false
            else (selectedName?.let { "Voter contre $it" } ?: "Touche un suspect") to
                (local.targetId != null && local.targetId != myVote)
        DayMode.HUNTER_SHOOT -> (selectedName?.let { "Tirer sur $it" } ?: "Choisis ta cible") to (local.targetId != null)
        else -> null to false
    }

    val chatLines = chat.map { message ->
        ChatLine(
            id = message.id,
            author = player(message.playerId)?.name ?: "?",
            text = message.text,
            mine = message.playerId == me.id,
        )
    }
    val canChat = mode == DayMode.DEBATE && chatOpen
    val chatHint = when {
        mode != DayMode.DEBATE || canChat -> null
        !me.alive -> "Les morts ne parlent pas : tu peux seulement lire."
        else -> "Le chat est fermé."
    }

    return JourUiState(
        loading = false,
        day = day,
        narration = narration,
        deadline = phaseDeadline,
        durationMs = phaseDurationMs,
        mode = mode,
        announcements = announcements,
        cells = cells,
        voteEntries = voteEntries,
        selectedId = local.targetId,
        myVoteName = player(myVote)?.name,
        confirmLabel = confirmLabel,
        canConfirm = canConfirm,
        canSkipDebate = mode == DayMode.DEBATE && me.isHost,
        spectator = !me.alive,
        chatLines = chatLines,
        canChat = canChat,
        chatHint = chatHint,
    )
}

interface JourActions {
    fun select(playerId: String) {}
    fun confirm() {}
    fun skipDebate() {}
    fun sendChat(text: String) {}
    fun leave() {}
}

sealed interface JourEvent {
    data object Left : JourEvent
}

@HiltViewModel
class JourViewModel @Inject constructor(
    observeGameStateUseCase: ObserveGameStateUseCase,
    private val sendActionUseCase: SendActionUseCase,
    private val leaveRoomUseCase: LeaveRoomUseCase,
) : ViewModel(), JourActions {

    private val gameState = observeGameStateUseCase()
    private val selection = MutableStateFlow(DaySelection())

    val state: StateFlow<JourUiState> = combine(gameState, selection) { game, selection ->
        game?.toJourUiState(selection) ?: JourUiState()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), JourUiState())

    private val _events = Channel<JourEvent>(Channel.BUFFERED)
    val events: Flow<JourEvent> = _events.receiveAsFlow()

    override fun select(playerId: String) {
        val game = gameState.value ?: return
        if (playerId !in game.action?.targets.orEmpty()) return
        selection.value = DaySelection(game.stepKey, playerId)
    }

    override fun confirm() {
        val game = gameState.value ?: return
        val ui = game.toJourUiState(selection.value)
        val target = ui.selectedId ?: return
        if (!ui.canConfirm) return
        when (ui.mode) {
            DayMode.VOTE -> sendActionUseCase(PlayerAction.DayVote(target))
            DayMode.HUNTER_SHOOT -> sendActionUseCase(PlayerAction.HunterShoot(target))
            else -> Unit
        }
    }

    override fun skipDebate() = sendActionUseCase(PlayerAction.SkipDebate)

    override fun sendChat(text: String) {
        val game = gameState.value ?: return
        if (!game.chatOpen) return
        val message = Validation.normalizeChatMessage(text) ?: return
        sendActionUseCase(PlayerAction.SendChat(message))
    }

    override fun leave() {
        viewModelScope.launch {
            leaveRoomUseCase()
            _events.send(JourEvent.Left)
        }
    }
}
