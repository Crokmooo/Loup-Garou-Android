package fr.lynx.loupgarou.data.network

import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

/** API externe DiceBear (https://www.dicebear.com) : génération d'avatars à partir d'une graine. */
interface AvatarApiService {

    @GET("{style}/png")
    suspend fun avatar(
        @Path("style") style: String,
        @Query("seed") seed: String,
        @Query("size") size: Int,
    ): ResponseBody
}
