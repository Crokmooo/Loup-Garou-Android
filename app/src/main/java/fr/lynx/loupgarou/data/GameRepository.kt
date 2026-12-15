package fr.lynx.loupgarou.data

import fr.lynx.loupgarou.domain.model.ConnectionStatus
import fr.lynx.loupgarou.domain.model.GameEvent
import fr.lynx.loupgarou.domain.model.GameState
import fr.lynx.loupgarou.domain.model.PlayerAction
import fr.lynx.loupgarou.domain.model.Profil
import fr.lynx.loupgarou.domain.model.RoomSettings
import fr.lynx.loupgarou.domain.model.Session
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Accès au serveur de jeu : REST pour les rooms, WebSocket pour l'état temps réel.
 * Les règles du jeu sont sur le serveur : ce repository ne fait que transmettre.
 */
interface GameRepository {
    val session: StateFlow<Session?>
    val state: StateFlow<GameState?>
    val connection: StateFlow<ConnectionStatus>
    val events: Flow<GameEvent>

    suspend fun createRoom(profil: Profil, settings: RoomSettings): Result<Session>
    suspend fun joinRoom(code: String, profil: Profil): Result<Session>

    /** Reprend la room mémorisée si elle existe encore côté serveur. */
    suspend fun resumeSession(): Result<Session?>

    suspend fun startGame(): Result<Unit>
    suspend fun addBots(count: Int): Result<Unit>
    suspend fun leaveRoom()

    fun send(action: PlayerAction)
}
