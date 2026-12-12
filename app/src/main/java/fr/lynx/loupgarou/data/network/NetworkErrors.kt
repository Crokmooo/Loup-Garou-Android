package fr.lynx.loupgarou.data.network

import com.google.gson.Gson
import fr.lynx.loupgarou.data.network.dto.ErrorDto
import fr.lynx.loupgarou.domain.model.GameError
import fr.lynx.loupgarou.domain.model.GameException
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

/** Exécute un appel réseau et convertit toute erreur en [GameException] lisible par les ViewModels. */
suspend fun <T> apiCall(gson: Gson, block: suspend () -> T): Result<T> =
    try {
        Result.success(block())
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Result.failure(error.toGameException(gson))
    }

fun Throwable.toGameException(gson: Gson): GameException = when (this) {
    is GameException -> this
    is HttpException -> GameException(errorFromResponse(response(), code(), gson), this)
    is SocketTimeoutException -> GameException(GameError.TIMEOUT, this)
    is IOException -> GameException(GameError.NETWORK, this)
    else -> GameException(GameError.UNKNOWN, this)
}

/** Pour les endpoints sans corps de réponse : lève une [HttpException] si le code n'est pas 2xx. */
fun Response<*>.orThrow() {
    if (!isSuccessful) throw HttpException(this)
}

private fun errorFromResponse(response: Response<*>?, code: Int, gson: Gson): GameError {
    val body = runCatching { response?.errorBody()?.string() }.getOrNull()
    val parsed = body?.let { runCatching { gson.fromJson(it, ErrorDto::class.java) }.getOrNull() }
    val fromBody = GameError.fromCode(parsed?.error)
    return when {
        fromBody != GameError.UNKNOWN -> fromBody
        code >= 500 -> GameError.SERVER
        else -> GameError.UNKNOWN
    }
}
