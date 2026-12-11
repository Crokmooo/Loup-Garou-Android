package fr.lynx.loupgarou.data.repository

import fr.lynx.loupgarou.data.ProfilRepository
import fr.lynx.loupgarou.data.local.ProfilDao
import fr.lynx.loupgarou.data.local.ProfilEntity
import fr.lynx.loupgarou.data.local.toDomain
import fr.lynx.loupgarou.data.local.toSessionOrNull
import fr.lynx.loupgarou.domain.model.Profil
import fr.lynx.loupgarou.domain.model.Session
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class LocalProfilRepository @Inject constructor(
    private val dao: ProfilDao,
) : ProfilRepository {

    override val profil: Flow<Profil?> = dao.observe().map { it?.toDomain() }

    override suspend fun saveProfil(profil: Profil) {
        // On conserve la session en cours : modifier son pseudo ne fait pas quitter la room.
        val current = dao.get()
        dao.upsert(
            ProfilEntity(
                pseudo = profil.pseudo.trim(),
                avatarSeed = profil.avatar.seed,
                avatarUrl = profil.avatar.url,
                activeRoomCode = current?.activeRoomCode,
                activePlayerId = current?.activePlayerId,
                activeToken = current?.activeToken,
            )
        )
    }

    override suspend fun activeSession(): Session? = dao.get()?.toSessionOrNull()

    override suspend fun saveSession(session: Session) =
        dao.updateSession(session.roomCode, session.playerId, session.token)

    override suspend fun clearSession() = dao.updateSession(null, null, null)
}
