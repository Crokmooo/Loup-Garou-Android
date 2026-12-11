package fr.lynx.loupgarou.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfilDao {
    @Query("SELECT * FROM profil WHERE id = 0")
    fun observe(): Flow<ProfilEntity?>

    @Query("SELECT * FROM profil WHERE id = 0")
    suspend fun get(): ProfilEntity?

    @Upsert
    suspend fun upsert(profil: ProfilEntity)

    @Query("UPDATE profil SET activeRoomCode = :roomCode, activePlayerId = :playerId, activeToken = :token WHERE id = 0")
    suspend fun updateSession(roomCode: String?, playerId: String?, token: String?)
}
