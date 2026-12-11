package fr.lynx.loupgarou.domain.usecase

import fr.lynx.loupgarou.data.GameRepository
import fr.lynx.loupgarou.data.ProfilRepository
import fr.lynx.loupgarou.domain.Validation
import fr.lynx.loupgarou.domain.model.GameError
import fr.lynx.loupgarou.domain.model.GameException
import fr.lynx.loupgarou.domain.model.Profil
import fr.lynx.loupgarou.domain.model.RoomSettings
import fr.lynx.loupgarou.domain.model.Session
import kotlinx.coroutines.flow.first
import javax.inject.Inject

private suspend fun ProfilRepository.requireProfil(): Profil =
    profil.first() ?: throw GameException(GameError.INVALID_NAME)

// Usecase CREATE ROOM
class CreateRoomUseCase @Inject constructor(
    private val gameRepository: GameRepository,
    private val profilRepository: ProfilRepository,
) {
    suspend operator fun invoke(settings: RoomSettings): Result<Session> =
        runCatching { profilRepository.requireProfil() }
            .fold(onSuccess = { gameRepository.createRoom(it, settings) }, onFailure = { Result.failure(it) })
}

// Usecase JOIN ROOM : le code est normalisé et vérifié avant tout appel réseau
class JoinRoomUseCase @Inject constructor(
    private val gameRepository: GameRepository,
    private val profilRepository: ProfilRepository,
) {
    suspend operator fun invoke(rawCode: String): Result<Session> {
        val code = Validation.normalizeRoomCode(rawCode)
        if (!Validation.isValidRoomCode(code)) return Result.failure(GameException(GameError.ROOM_NOT_FOUND))
        return runCatching { profilRepository.requireProfil() }
            .fold(onSuccess = { gameRepository.joinRoom(code, it) }, onFailure = { Result.failure(it) })
    }
}

// Usecase RESUME SESSION (reconnexion automatique)
class ResumeSessionUseCase @Inject constructor(private val repository: GameRepository) {
    suspend operator fun invoke(): Result<Session?> = repository.resumeSession()
}

// Usecase START GAME (hôte uniquement, vérifié par le serveur)
class StartGameUseCase @Inject constructor(private val repository: GameRepository) {
    suspend operator fun invoke(): Result<Unit> = repository.startGame()
}

// Usecase ADD BOTS (mode démo, pour tester sans 6 téléphones)
class AddBotsUseCase @Inject constructor(private val repository: GameRepository) {
    suspend operator fun invoke(count: Int = 1): Result<Unit> = repository.addBots(count)
}

// Usecase LEAVE ROOM
class LeaveRoomUseCase @Inject constructor(private val repository: GameRepository) {
    suspend operator fun invoke() = repository.leaveRoom()
}
