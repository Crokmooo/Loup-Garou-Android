package fr.lynx.loupgarou.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [ProfilEntity::class, PartieEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profilDao(): ProfilDao
    abstract fun partieDao(): PartieDao
}
