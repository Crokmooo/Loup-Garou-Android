package fr.lynx.loupgarou.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import fr.lynx.loupgarou.data.local.AppDatabase
import fr.lynx.loupgarou.data.local.PartieDao
import fr.lynx.loupgarou.data.local.ProfilDao
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "loupgarou.db").build()

    @Provides
    fun provideProfilDao(database: AppDatabase): ProfilDao = database.profilDao()

    @Provides
    fun providePartieDao(database: AppDatabase): PartieDao = database.partieDao()
}
