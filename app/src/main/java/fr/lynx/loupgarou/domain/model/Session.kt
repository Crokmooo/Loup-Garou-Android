package fr.lynx.loupgarou.domain.model

/** Place d'un joueur dans une room, conservée pour pouvoir se reconnecter. */
data class Session(
    val roomCode: String,
    val playerId: String,
    val token: String,
)

data class RoleComposition(
    val werewolves: Int,
    val seer: Boolean,
    val witch: Boolean,
    val hunter: Boolean,
    val villagers: Int,
) {
    val total: Int get() = werewolves + villagers + listOf(seer, witch, hunter).count { it }
}

data class RoomSettings(
    val maxPlayers: Int,
    val composition: RoleComposition,
    val nightSeconds: Int,
    val debateSeconds: Int,
    val voteSeconds: Int,
)
