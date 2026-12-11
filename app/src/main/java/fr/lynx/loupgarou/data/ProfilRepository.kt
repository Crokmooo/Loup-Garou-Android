package fr.lynx.loupgarou.data

import fr.lynx.loupgarou.domain.model.Profil
import fr.lynx.loupgarou.domain.model.Session
import kotlinx.coroutines.flow.Flow

interface ProfilRepository {
    /** Profil local (null tant que le joueur n'a rien enregistré). */
    val profil: Flow<Profil?>

    suspend fun saveProfil(profil: Profil)

    /** Room en cours, conservée pour la reconnexion automatique. */
    suspend fun activeSession(): Session?
    suspend fun saveSession(session: Session)
    suspend fun clearSession()
}
