package fr.lynx.loupgarou.data.network.dto

import fr.lynx.loupgarou.domain.model.PlayerAction

/** PlayerAction -> message JSON attendu par le serveur sur le WebSocket. */
fun PlayerAction.toMessage(): Map<String, Any?> = when (this) {
    is PlayerAction.SetReady -> mapOf("type" to "READY", "ready" to ready)
    is PlayerAction.Kick -> mapOf("type" to "KICK", "playerId" to playerId)
    PlayerAction.SkipDebate -> mapOf("type" to "SKIP")
    PlayerAction.Restart -> mapOf("type" to "RESTART")
    is PlayerAction.WolfVote -> mapOf("type" to "WOLF_VOTE", "targetId" to targetId)
    is PlayerAction.SeerLook -> mapOf("type" to "SEER_LOOK", "targetId" to targetId)
    is PlayerAction.Witch -> mapOf("type" to "WITCH", "save" to save, "killTargetId" to killTargetId)
    is PlayerAction.DayVote -> mapOf("type" to "DAY_VOTE", "targetId" to targetId)
    is PlayerAction.HunterShoot -> mapOf("type" to "HUNTER_SHOOT", "targetId" to targetId)
    is PlayerAction.SendChat -> mapOf("type" to "CHAT", "text" to text)
}
