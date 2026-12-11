package fr.lynx.loupgarou.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import fr.lynx.loupgarou.domain.model.Avatar
import fr.lynx.loupgarou.domain.model.Profil
import fr.lynx.loupgarou.domain.model.Session

/** Une seule ligne : le profil du joueur de ce téléphone. */
@Entity(tableName = "profil")
data class ProfilEntity(
    @PrimaryKey val id: Int = SINGLE_ID,
    val pseudo: String,
    val avatarSeed: String,
    val avatarUrl: String?,
    val activeRoomCode: String? = null,
    val activePlayerId: String? = null,
    val activeToken: String? = null,
) {
    companion object {
        const val SINGLE_ID = 0
    }
}

fun ProfilEntity.toDomain(): Profil = Profil(pseudo = pseudo, avatar = Avatar(avatarSeed, avatarUrl))

fun ProfilEntity.toSessionOrNull(): Session? {
    val code = activeRoomCode ?: return null
    val playerId = activePlayerId ?: return null
    val token = activeToken ?: return null
    return Session(code, playerId, token)
}
