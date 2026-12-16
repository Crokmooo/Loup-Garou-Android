package fr.lynx.loupgarou.ui.nuit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import fr.lynx.loupgarou.domain.model.ActionKind
import fr.lynx.loupgarou.domain.model.GameState
import fr.lynx.loupgarou.domain.model.Phase
import fr.lynx.loupgarou.domain.model.PlayerAction
import fr.lynx.loupgarou.domain.model.Role
import fr.lynx.loupgarou.domain.usecase.LeaveRoomUseCase
import fr.lynx.loupgarou.domain.usecase.ObserveGameStateUseCase
import fr.lynx.loupgarou.domain.usecase.SendActionUseCase
import fr.lynx.loupgarou.ui.common.label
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

enum class NightMode { INTRO, WOLVES, SEER, WITCH, SLEEPING, DEAD }

data class WitchUi(
    val victimName: String?,
    val canSave: Boolean,
    val save: Boolean,
    val canPoison: Boolean,
)

data class NuitUiState(
    val loading: Boolean = true,
    val day: Int = 1,
    val role: Role? = null,
    val teammates: List<String> = emptyList(),
    val narration: String = "",
    val deadline: Long? = null,
    val durationMs: Long = 0,
    val mode: NightMode = NightMode.SLEEPING,
    val cells: List<PlayerCell> = emptyList(),
    val selectedId: String? = null,
    val confirmLabel: String? = null,
    val canConfirm: Boolean = false,
    val info: String? = null,
    val witch: WitchUi? = null,
)

/** Choix local du joueur, remis à zéro à chaque nouvelle étape de la nuit. */
data class NightSelection(val stepKey: String = "", val targetId: String? = null, val save: Boolean = false)

private val GameState.stepKey: String get() = "$day-$phase"

/** Transformation état serveur -> écran de nuit, selon le rôle du joueur. */
fun GameState.toNuitUiState(selection: NightSelection): NuitUiState {
    val local = if (selection.stepKey == stepKey) selection else NightSelection(stepKey)
    val kind = action?.kind
    val todaySeerResult = seerResults.lastOrNull { it.day == day }
    val mode = when {
        !me.alive -> NightMode.DEAD
        phase == Phase.NIGHT_INTRO -> NightMode.INTRO
        kind == ActionKind.WOLF_VOTE -> NightMode.WOLVES
        kind == ActionKind.SEER_LOOK -> NightMode.SEER
        // Le serveur passe à la sorcière dès le sondage : le résultat reste affiché jusqu'au matin.
        phase.isNight && todaySeerResult != null -> NightMode.SEER
        kind == ActionKind.WITCH -> NightMode.WITCH
        else -> NightMode.SLEEPING
    }
    val targets = action?.targets.orEmpty().toSet()
    val selectedName = player(local.targetId)?.name
    val wolfVoteCount = wolfVotes.groupingBy { it.targetId }.eachCount()
    val seenRoles = seerResults.associate { it.playerId to it.role }

    val cells = when (mode) {
        NightMode.WOLVES, NightMode.SEER, NightMode.WITCH -> alivePlayers.map { p ->
            PlayerCell(
                id = p.id,
                name = if (p.id == me.id) "${p.name} (toi)" else p.name,
                avatarUrl = p.avatarUrl,
                caption = when (mode) {
                    NightMode.WOLVES -> when {
                        p.role == Role.WEREWOLF -> "Loup"
                        (wolfVoteCount[p.id] ?: 0) > 0 -> "🐺 × ${wolfVoteCount[p.id]}"
                        else -> null
                    }
                    NightMode.SEER -> seenRoles[p.id]?.label
                    else -> if (p.id == witch?.victimId) "Attaqué·e" else null
                },
                selectable = p.id in targets,
                danger = mode != NightMode.SEER,
            )
        }
        else -> emptyList()
    }

    val witchUi = if (mode == NightMode.WITCH) {
        WitchUi(
            victimName = player(witch?.victimId)?.name,
            canSave = witch?.hasLifePotion == true && witch.victimId != null,
            save = local.save,
            canPoison = witch?.hasDeathPotion == true,
        )
    } else null

    val (confirmLabel, canConfirm) = when (mode) {
        NightMode.WOLVES -> (selectedName?.let { "Dévorer $it" } ?: "Choisis une victime") to
            (local.targetId != null && local.targetId != myVote)
        NightMode.SEER -> if (todaySeerResult != null) null to false
            else (selectedName?.let { "Sonder $it" } ?: "Choisis un joueur") to (local.targetId != null)
        NightMode.WITCH -> "Valider mes potions" to (local.save || local.targetId != null)
        else -> null to false
    }

    val info = when (mode) {
        NightMode.INTRO -> "Découvre ton rôle en secret, puis ferme les yeux."
        NightMode.WOLVES -> myVote?.let { "Ton vote : ${player(it)?.name}. La meute doit être unanime." }
            ?: "Choisissez ensemble une victime : la meute doit être unanime."
        NightMode.SEER -> todaySeerResult?.let { "${player(it.playerId)?.name} est ${it.role.label}." }
            ?: "Choisis un joueur dont tu veux découvrir le rôle."
        NightMode.WITCH -> witchUi?.victimName?.let { "Les loups ont attaqué $it." } ?: "Personne n'a été attaqué cette nuit."
        NightMode.SLEEPING -> "Le village dort… Garde les yeux fermés."
        NightMode.DEAD -> "Tu es mort : tu observes la nuit en silence."
    }

    return NuitUiState(
        loading = false,
        day = day,
        role = me.role,
        teammates = if (me.role == Role.WEREWOLF) {
            players.filter { it.role == Role.WEREWOLF && it.id != me.id }.map { it.name }
        } else emptyList(),
        narration = narration,
        deadline = phaseDeadline,
        durationMs = phaseDurationMs,
        mode = mode,
        cells = cells,
        selectedId = local.targetId,
        confirmLabel = confirmLabel,
        canConfirm = canConfirm,
        info = info,
        witch = witchUi,
    )
}

interface NuitActions {
    fun select(playerId: String) {}
    fun toggleSave() {}
    fun confirm() {}
    fun skipWitch() {}
    fun leave() {}
}

sealed interface NuitEvent {
    data object Left : NuitEvent
}

@HiltViewModel
class NuitViewModel @Inject constructor(
    observeGameStateUseCase: ObserveGameStateUseCase,
    private val sendActionUseCase: SendActionUseCase,
    private val leaveRoomUseCase: LeaveRoomUseCase,
) : ViewModel(), NuitActions {

    private val gameState = observeGameStateUseCase()
    private val selection = MutableStateFlow(NightSelection())

    val state: StateFlow<NuitUiState> = combine(gameState, selection) { game, selection ->
        game?.toNuitUiState(selection) ?: NuitUiState()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NuitUiState())

    private val _events = Channel<NuitEvent>(Channel.BUFFERED)
    val events: Flow<NuitEvent> = _events.receiveAsFlow()

    override fun select(playerId: String) {
        val game = gameState.value ?: return
        if (playerId !in game.action?.targets.orEmpty()) return
        selection.update { current ->
            val base = if (current.stepKey == game.stepKey) current else NightSelection(game.stepKey)
            // Second appui sur la même cible = désélection (utile pour la potion de mort).
            base.copy(targetId = if (base.targetId == playerId) null else playerId)
        }
    }

    override fun toggleSave() {
        val game = gameState.value ?: return
        selection.update { current ->
            val base = if (current.stepKey == game.stepKey) current else NightSelection(game.stepKey)
            base.copy(save = !base.save)
        }
    }

    override fun confirm() {
        val game = gameState.value ?: return
        val ui = game.toNuitUiState(selection.value)
        if (!ui.canConfirm) return
        val target = ui.selectedId
        when (ui.mode) {
            NightMode.WOLVES -> target?.let { sendActionUseCase(PlayerAction.WolfVote(it)) }
            NightMode.SEER -> target?.let { sendActionUseCase(PlayerAction.SeerLook(it)) }
            NightMode.WITCH -> sendActionUseCase(PlayerAction.Witch(save = ui.witch?.save == true, killTargetId = target))
            else -> Unit
        }
    }

    override fun skipWitch() = sendActionUseCase(PlayerAction.Witch(save = false, killTargetId = null))

    override fun leave() {
        viewModelScope.launch {
            leaveRoomUseCase()
            _events.send(NuitEvent.Left)
        }
    }
}
