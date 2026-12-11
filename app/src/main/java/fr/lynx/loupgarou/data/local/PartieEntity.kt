package fr.lynx.loupgarou.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import fr.lynx.loupgarou.domain.model.Partie
import fr.lynx.loupgarou.domain.model.Role

@Entity(tableName = "partie")
data class PartieEntity(
    @PrimaryKey val gameId: String,
    val dateMillis: Long,
    val role: String,
    val won: Boolean,
)

fun PartieEntity.toDomainOrNull(): Partie? {
    val validRole = Role.fromCode(role) ?: return null
    return Partie(gameId = gameId, dateMillis = dateMillis, role = validRole, won = won)
}

fun Partie.toEntity(): PartieEntity = PartieEntity(gameId, dateMillis, role.name, won)
