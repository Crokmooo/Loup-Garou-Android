package fr.lynx.loupgarou.data.network

import fr.lynx.loupgarou.data.network.dto.BotsRequest
import fr.lynx.loupgarou.data.network.dto.CreateRoomRequest
import fr.lynx.loupgarou.data.network.dto.JoinRoomRequest
import fr.lynx.loupgarou.data.network.dto.SessionDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Path

/** API REST du serveur de jeu : tout ce qui concerne les rooms. L'état de partie passe par le WebSocket. */
interface GameApiService {

    @POST("api/rooms")
    suspend fun createRoom(@Body body: CreateRoomRequest): SessionDto

    @POST("api/rooms/{code}/join")
    suspend fun joinRoom(@Path("code") code: String, @Body body: JoinRoomRequest): SessionDto

    @GET("api/rooms/{code}/session")
    suspend fun session(@Path("code") code: String, @Header("Authorization") auth: String): SessionDto

    @POST("api/rooms/{code}/start")
    suspend fun startGame(@Path("code") code: String, @Header("Authorization") auth: String): Response<Unit>

    @POST("api/rooms/{code}/leave")
    suspend fun leaveRoom(@Path("code") code: String, @Header("Authorization") auth: String): Response<Unit>

    @POST("api/rooms/{code}/bots")
    suspend fun addBots(
        @Path("code") code: String,
        @Header("Authorization") auth: String,
        @Body body: BotsRequest,
    ): Response<Unit>
}

fun bearer(token: String) = "Bearer $token"
