package fr.lynx.loupgarou.domain.usecase

import fr.lynx.loupgarou.data.GameRepository
import fr.lynx.loupgarou.data.PartieRepository
import fr.lynx.loupgarou.domain.model.ConnectionStatus
import fr.lynx.loupgarou.domain.model.GameEvent
import fr.lynx.loupgarou.domain.model.GameState
import fr.lynx.loupgarou.domain.model.Partie
import fr.lynx.loupgarou.domain.model.PlayerAction
import fr.lynx.loupgarou.domain.model.RoomStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

// Usecase OBSERVE GAME STATE (WebSocket)
class ObserveGameStateUseCase @Inject constructor(private val repository: GameRepository) {
    operator fun invoke(): StateFlow<GameState?> = repository.state
}

// Usecase OBSERVE GAME EVENTS (exclusion, room fermée, action refusée)
class ObserveGameEventsUseCase @Inject constructor(private val repository: GameRepository) {
    operator fun invoke(): Flow<GameEvent> = repository.events
}

// Usecase OBSERVE CONNECTION
class ObserveConnectionUseCase @Inject constructor(private val repository: GameRepository) {
    operator fun invoke(): StateFlow<ConnectionStatus> = repository.connection
}

// Usecase SEND ACTION (vote, potion, tir…) : le serveur valide tout
class SendActionUseCase @Inject constructor(private val repository: GameRepository) {
    operator fun invoke(action: PlayerAction) = repository.send(action)
}

// Usecase RECORD FINISHED GAME : enregistre la partie terminée dans l'historique local
class RecordFinishedGameUseCase @Inject constructor(private val repository: PartieRepository) {
    suspend operator fun invoke(state: GameState, dateMillis: Long = System.currentTimeMillis()): Boolean {
        if (state.status != RoomStatus.ENDED) return false
        val gameId = state.gameId ?: return false
        val role = state.me.role ?: return false
        val won = state.iWon ?: return false
        repository.record(Partie(gameId = gameId, dateMillis = dateMillis, role = role, won = won))
        return true
    }
}
