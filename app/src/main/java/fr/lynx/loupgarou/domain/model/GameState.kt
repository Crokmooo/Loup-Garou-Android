package fr.lynx.loupgarou.domain.model

enum class RoomStatus { LOBBY, IN_GAME, ENDED }

enum class Phase(val isNight: Boolean) {
    LOBBY(false),
    NIGHT_INTRO(true),
    NIGHT_WOLVES(true),
    NIGHT_SEER(true),
    NIGHT_WITCH(true),
    DAY_ANNOUNCE(false),
    HUNTER(false),
    DAY_DEBATE(false),
    DAY_VOTE(false),
    DAY_RESULT(false),
    ENDED(false),
}

enum class ActionKind { WOLF_VOTE, SEER_LOOK, WITCH, DAY_VOTE, HUNTER_SHOOT }

enum class DeathCause { DEVOURED, POISONED, VOTED, SHOT, LEFT }

data class Player(
    val id: String,
    val name: String,
    val avatarUrl: String?,
    val isHost: Boolean,
    val isBot: Boolean,
    val ready: Boolean,
    val connected: Boolean,
    val alive: Boolean,
    /** null = rôle caché pour ce joueur. */
    val role: Role?,
)

data class Me(val id: String, val role: Role?, val alive: Boolean, val isHost: Boolean)

data class AvailableAction(val kind: ActionKind, val targets: List<String>)

data class Vote(val voterId: String, val targetId: String)

data class SeerResult(val day: Int, val playerId: String, val role: Role)

data class WitchInfo(val victimId: String?, val hasLifePotion: Boolean, val hasDeathPotion: Boolean)

data class Death(val day: Int, val playerId: String, val role: Role?, val cause: DeathCause)

data class VoteOutcome(val day: Int, val targetId: String?, val votes: Int)

data class ChatMessage(val id: Long, val playerId: String, val text: String)

/** État d'une room tel que le serveur l'a calculé pour CE joueur (déjà filtré). */
data class GameState(
    val roomCode: String,
    val gameId: String?,
    val status: RoomStatus,
    val phase: Phase,
    val day: Int,
    val narration: String,
    /** Échéance de la phase, en temps monotone local (SystemClock.elapsedRealtime), ou null sans minuteur. */
    val phaseDeadline: Long?,
    val phaseDurationMs: Long,
    val hostId: String?,
    val minPlayers: Int,
    val settings: RoomSettings,
    val me: Me,
    val players: List<Player>,
    val action: AvailableAction?,
    val myVote: String?,
    val wolfVotes: List<Vote>,
    val dayVotes: List<Vote>,
    val voteCandidates: List<String>?,
    val seerResults: List<SeerResult>,
    val witch: WitchInfo?,
    val hunterId: String?,
    val deaths: List<Death>,
    val votes: List<VoteOutcome>,
    val winner: Camp?,
    val chat: List<ChatMessage> = emptyList(),
    val chatOpen: Boolean = false,
) {
    fun player(id: String?): Player? = players.firstOrNull { it.id == id }

    val alivePlayers: List<Player> get() = players.filter { it.alive }

    /** Écran de jeu à afficher pour cet état. */
    val screen: GameScreen
        get() = when {
            status == RoomStatus.LOBBY -> GameScreen.LOBBY
            status == RoomStatus.ENDED -> GameScreen.FIN
            phase.isNight -> GameScreen.NUIT
            else -> GameScreen.JOUR
        }

    val iWon: Boolean? get() = winner?.let { me.role?.camp == it }
}

enum class GameScreen { LOBBY, NUIT, JOUR, FIN }

/** Événements ponctuels reçus du serveur (pas de l'état). */
sealed interface GameEvent {
    data object Kicked : GameEvent
    data object RoomClosed : GameEvent
    data class ActionRejected(val error: GameError) : GameEvent
}

enum class ConnectionStatus { DISCONNECTED, CONNECTING, CONNECTED }

/** Ce que le joueur peut envoyer au maître du jeu. */
sealed interface PlayerAction {
    data class SetReady(val ready: Boolean) : PlayerAction
    data class Kick(val playerId: String) : PlayerAction
    data object SkipDebate : PlayerAction
    data object Restart : PlayerAction
    data class WolfVote(val targetId: String) : PlayerAction
    data class SeerLook(val targetId: String) : PlayerAction
    data class Witch(val save: Boolean, val killTargetId: String?) : PlayerAction
    data class DayVote(val targetId: String) : PlayerAction
    data class HunterShoot(val targetId: String) : PlayerAction
    data class SendChat(val text: String) : PlayerAction
}
