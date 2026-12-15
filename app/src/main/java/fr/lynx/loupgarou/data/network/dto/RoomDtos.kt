package fr.lynx.loupgarou.data.network.dto

import fr.lynx.loupgarou.domain.model.RoleComposition
import fr.lynx.loupgarou.domain.model.RoomSettings
import fr.lynx.loupgarou.domain.model.Session

data class CreateRoomRequest(val name: String, val avatarUrl: String?, val settings: SettingsDto)

data class JoinRoomRequest(val name: String, val avatarUrl: String?)

data class BotsRequest(val count: Int)

data class ErrorDto(val error: String?)

data class SessionDto(
    val roomCode: String?,
    val playerId: String?,
    val token: String?,
    val status: String?,
    val isHost: Boolean?,
)

data class SettingsDto(
    val maxPlayers: Int?,
    val composition: Map<String, Int>?,
    val nightSeconds: Int?,
    val debateSeconds: Int?,
    val voteSeconds: Int?,
)

// SessionDto -> Session
fun SessionDto.toDomainOrNull(): Session? {
    val validCode = roomCode?.takeIf { it.isNotBlank() } ?: return null
    val validPlayer = playerId?.takeIf { it.isNotBlank() } ?: return null
    val validToken = token?.takeIf { it.isNotBlank() } ?: return null
    return Session(validCode, validPlayer, validToken)
}

// RoomSettings -> SettingsDto (envoyé au serveur à la création)
fun RoomSettings.toDto(): SettingsDto = SettingsDto(
    maxPlayers = maxPlayers,
    composition = mapOf(
        "WEREWOLF" to composition.werewolves,
        "SEER" to if (composition.seer) 1 else 0,
        "WITCH" to if (composition.witch) 1 else 0,
        "HUNTER" to if (composition.hunter) 1 else 0,
        "VILLAGER" to composition.villagers,
    ),
    nightSeconds = nightSeconds,
    debateSeconds = debateSeconds,
    voteSeconds = voteSeconds,
)

// SettingsDto -> RoomSettings
fun SettingsDto.toDomainOrNull(): RoomSettings? {
    val validMax = maxPlayers?.takeIf { it > 0 } ?: return null
    val roles = composition.orEmpty()
    return RoomSettings(
        maxPlayers = validMax,
        composition = RoleComposition(
            werewolves = roles["WEREWOLF"] ?: 1,
            seer = (roles["SEER"] ?: 0) > 0,
            witch = (roles["WITCH"] ?: 0) > 0,
            hunter = (roles["HUNTER"] ?: 0) > 0,
            villagers = roles["VILLAGER"] ?: 0,
        ),
        nightSeconds = nightSeconds ?: 30,
        debateSeconds = debateSeconds ?: 120,
        voteSeconds = voteSeconds ?: 60,
    )
}
