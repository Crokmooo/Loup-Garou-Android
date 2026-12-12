package fr.lynx.loupgarou.di

import javax.inject.Qualifier

/** Scope de coroutines qui vit aussi longtemps que l'application (connexion WebSocket). */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope
