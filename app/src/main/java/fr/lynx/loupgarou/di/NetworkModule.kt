package fr.lynx.loupgarou.di

import android.util.Log
import com.google.gson.Gson
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import fr.lynx.loupgarou.BuildConfig
import fr.lynx.loupgarou.data.network.AvatarApiService
import fr.lynx.loupgarou.data.network.DICEBEAR_URL
import fr.lynx.loupgarou.data.network.GAME_SERVER_URL
import fr.lynx.loupgarou.data.network.GameApiService
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Named(GAME_SERVER_URL)
    fun provideGameServerUrl(): String = BuildConfig.GAME_SERVER_URL

    @Provides
    @Named(DICEBEAR_URL)
    fun provideDiceBearUrl(): String = BuildConfig.DICEBEAR_URL

    @Provides
    @Singleton
    fun provideGson(): Gson = Gson()

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .pingInterval(20, TimeUnit.SECONDS) // garde le WebSocket vivant et détecte les coupures
        .apply {
            if (BuildConfig.DEBUG) {
                val logging = HttpLoggingInterceptor { message ->
                    message.chunked(3_000).forEach { part -> Log.d("LoupGarouHTTP", part) }
                }.apply { level = HttpLoggingInterceptor.Level.BASIC }
                addInterceptor(logging)
            }
        }
        .build()

    @Provides
    @Singleton
    fun provideGameApiService(
        client: OkHttpClient,
        gson: Gson,
        @Named(GAME_SERVER_URL) baseUrl: String,
    ): GameApiService = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create(gson)) // Map JSON -> Data class
        .build()
        .create(GameApiService::class.java)

    @Provides
    @Singleton
    fun provideAvatarApiService(
        client: OkHttpClient,
        @Named(DICEBEAR_URL) baseUrl: String,
    ): AvatarApiService = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .build()
        .create(AvatarApiService::class.java)
}
