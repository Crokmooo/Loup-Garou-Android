package fr.lynx.loupgarou.data.network.dto

import fr.lynx.loupgarou.domain.model.ActionKind
import fr.lynx.loupgarou.domain.model.AvailableAction
import fr.lynx.loupgarou.domain.model.Camp
import fr.lynx.loupgarou.domain.model.ChatMessage
import fr.lynx.loupgarou.domain.model.Death
import fr.lynx.loupgarou.domain.model.DeathCause
import fr.lynx.loupgarou.domain.model.GameState
import fr.lynx.loupgarou.domain.model.Me
import fr.lynx.loupgarou.domain.model.Phase
import fr.lynx.loupgarou.domain.model.Player
import fr.lynx.loupgarou.domain.model.Role
import fr.lynx.loupgarou.domain.model.RoomStatus
import fr.lynx.loupgarou.domain.model.SeerResult
import fr.lynx.loupgarou.domain.model.Vote
import fr.lynx.loupgarou.domain.model.VoteOutcome
import fr.lynx.loupgarou.domain.model.WitchInfo

/** Message reçu sur le WebSocket : { type: STATE | ERROR | KICKED | ROOM_CLOSED, ... } */
data class SocketMessageDto(val type: String?, val state: GameStateDto?, val error: String?)

data class GameStateDto(
    val roomCode: String?,
    val gameId: String?,
    val status: String?,
    val phase: String?,
    val day: Int?,
    val narration: String?,
    val remainingMs: Long?,
    val phaseDurationMs: Long?,
    val hostId: String?,
    val minPlayers: Int?,
    val settings: SettingsDto?,
    val you: MeDto?,
    val players: List<PlayerDto>?,
    val action: ActionDto?,
    val myVote: String?,
    val wolfVotes: List<VoteDto>?,
    val dayVotes: List<VoteDto>?,
    val voteCandidates: List<String>?,
    val seerResults: List<SeerResultDto>?,
    val witch: WitchDto?,
    val hunterId: String?,
    val deaths: List<DeathDto>?,
    val votes: List<VoteOutcomeDto>?,
    val winner: String?,
    val chat: List<ChatMessageDto>?,
    val chatOpen: Boolean?,
)

data class MeDto(val id: String?, val role: String?, val alive: Boolean?, val isHost: Boolean?)

data class PlayerDto(
    val id: String?,
    val name: String?,
    val avatarUrl: String?,
    val isHost: Boolean?,
    val isBot: Boolean?,
    val ready: Boolean?,
    val connected: Boolean?,
    val alive: Boolean?,
    val role: String?,
)

data class ActionDto(val kind: String?, val targets: List<String>?)

data class VoteDto(val voterId: String?, val targetId: String?)

data class SeerResultDto(val day: Int?, val playerId: String?, val role: String?)

data class WitchDto(val victimId: String?, val hasLifePotion: Boolean?, val hasDeathPotion: Boolean?)

data class DeathDto(val day: Int?, val playerId: String?, val role: String?, val cause: String?)

data class VoteOutcomeDto(val day: Int?, val targetId: String?, val votes: Int?)

data class ChatMessageDto(val id: Long?, val playerId: String?, val text: String?)

/**
 * GameStateDto -> GameState. Rejette un état incomplet plutôt que d'afficher n'importe quoi.
 * [receivedAt] (temps monotone local) sert à convertir le temps restant en échéance locale,
 * ce qui évite tout souci de décalage d'horloge entre téléphones et serveur.
 */
fun GameStateDto.toDomainOrNull(receivedAt: Long): GameState? {
    val validCode = roomCode?.takeIf { it.isNotBlank() } ?: return null
    val validStatus = enumOrNull<RoomStatus>(status) ?: return null
    val validPhase = enumOrNull<Phase>(phase) ?: return null
    val validSettings = settings?.toDomainOrNull() ?: return null
    val validMe = you?.toDomainOrNull() ?: return null

    return GameState(
        roomCode = validCode,
        gameId = gameId,
        status = validStatus,
        phase = validPhase,
        day = day ?: 0,
        narration = narration.orEmpty(),
        phaseDeadline = remainingMs?.let { receivedAt + it },
        phaseDurationMs = phaseDurationMs ?: 0,
        hostId = hostId,
        minPlayers = minPlayers ?: 6,
        settings = validSettings,
        me = validMe,
        players = players.orEmpty().mapNotNull { it.toDomainOrNull() },
        action = action?.toDomainOrNull(),
        myVote = myVote,
        wolfVotes = wolfVotes.orEmpty().mapNotNull { it.toDomainOrNull() },
        dayVotes = dayVotes.orEmpty().mapNotNull { it.toDomainOrNull() },
        voteCandidates = voteCandidates,
        seerResults = seerResults.orEmpty().mapNotNull { it.toDomainOrNull() },
        witch = witch?.let {
            WitchInfo(it.victimId, it.hasLifePotion ?: false, it.hasDeathPotion ?: false)
        },
        hunterId = hunterId,
        deaths = deaths.orEmpty().mapNotNull { it.toDomainOrNull() },
        votes = votes.orEmpty().map { VoteOutcome(it.day ?: 0, it.targetId, it.votes ?: 0) },
        winner = enumOrNull<Camp>(winner),
        chat = chat.orEmpty().mapNotNull { it.toDomainOrNull() },
        chatOpen = chatOpen ?: false,
    )
}

fun MeDto.toDomainOrNull(): Me? {
    val validId = id?.takeIf { it.isNotBlank() } ?: return null
    return Me(validId, Role.fromCode(role), alive ?: true, isHost ?: false)
}

fun PlayerDto.toDomainOrNull(): Player? {
    val validId = id?.takeIf { it.isNotBlank() } ?: return null
    val validName = name?.takeIf { it.isNotBlank() } ?: return null
    return Player(
        id = validId,
        name = validName,
        avatarUrl = avatarUrl,
        isHost = isHost ?: false,
        isBot = isBot ?: false,
        ready = ready ?: false,
        connected = connected ?: false,
        alive = alive ?: true,
        role = Role.fromCode(role),
    )
}

fun ActionDto.toDomainOrNull(): AvailableAction? {
    val validKind = enumOrNull<ActionKind>(kind) ?: return null
    return AvailableAction(validKind, targets.orEmpty())
}

fun VoteDto.toDomainOrNull(): Vote? {
    val voter = voterId ?: return null
    val target = targetId ?: return null
    return Vote(voter, target)
}

fun SeerResultDto.toDomainOrNull(): SeerResult? {
    val validPlayer = playerId ?: return null
    val validRole = Role.fromCode(role) ?: return null
    return SeerResult(day ?: 0, validPlayer, validRole)
}

fun DeathDto.toDomainOrNull(): Death? {
    val validPlayer = playerId ?: return null
    val validCause = enumOrNull<DeathCause>(cause) ?: return null
    return Death(day ?: 0, validPlayer, Role.fromCode(role), validCause)
}

fun ChatMessageDto.toDomainOrNull(): ChatMessage? {
    val validId = id ?: return null
    val validPlayer = playerId ?: return null
    val validText = text?.takeIf { it.isNotBlank() } ?: return null
    return ChatMessage(validId, validPlayer, validText)
}

private inline fun <reified T : Enum<T>> enumOrNull(name: String?): T? =
    enumValues<T>().firstOrNull { it.name == name }
