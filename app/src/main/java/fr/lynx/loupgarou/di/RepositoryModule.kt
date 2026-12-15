package fr.lynx.loupgarou.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import fr.lynx.loupgarou.data.AvatarRepository
import fr.lynx.loupgarou.data.GameRepository
import fr.lynx.loupgarou.data.PartieRepository
import fr.lynx.loupgarou.data.ProfilRepository
import fr.lynx.loupgarou.data.network.GameSocket
import fr.lynx.loupgarou.data.network.OkHttpGameSocket
import fr.lynx.loupgarou.data.repository.DiceBearAvatarRepository
import fr.lynx.loupgarou.data.repository.LocalPartieRepository
import fr.lynx.loupgarou.data.repository.LocalProfilRepository
import fr.lynx.loupgarou.data.repository.RemoteGameRepository
import javax.inject.Singleton

/** Associe chaque interface de repository à son implémentation. */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindProfilRepository(impl: LocalProfilRepository): ProfilRepository

    @Binds
    @Singleton
    abstract fun bindPartieRepository(impl: LocalPartieRepository): PartieRepository

    @Binds
    @Singleton
    abstract fun bindAvatarRepository(impl: DiceBearAvatarRepository): AvatarRepository

    @Binds
    @Singleton
    abstract fun bindGameRepository(impl: RemoteGameRepository): GameRepository

    @Binds
    @Singleton
    abstract fun bindGameSocket(impl: OkHttpGameSocket): GameSocket
}
