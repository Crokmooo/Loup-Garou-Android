package fr.lynx.loupgarou.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PartieDao {
    @Query("SELECT * FROM partie ORDER BY dateMillis DESC")
    fun observeAll(): Flow<List<PartieEntity>>

    /** IGNORE : une même partie n'est jamais enregistrée deux fois. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(partie: PartieEntity)
}
