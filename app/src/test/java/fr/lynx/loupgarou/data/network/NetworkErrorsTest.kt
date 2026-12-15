package fr.lynx.loupgarou.data.network

import com.google.gson.Gson
import fr.lynx.loupgarou.domain.model.GameError
import fr.lynx.loupgarou.domain.model.GameException
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.net.SocketTimeoutException

class NetworkErrorsTest {

    private val gson = Gson()

    private fun httpError(code: Int, body: String) =
        HttpException(Response.error<Any>(code, body.toResponseBody("application/json".toMediaType())))

    private suspend fun errorOf(block: suspend () -> Unit): GameError =
        (apiCall(gson, block).exceptionOrNull() as GameException).error

    @Test
    fun `le code metier renvoye par le serveur est conserve`() = runTest {
        assertEquals(GameError.ROOM_FULL, errorOf { throw httpError(409, """{"error":"ROOM_FULL"}""") })
        assertEquals(GameError.ROOM_NOT_FOUND, errorOf { throw httpError(404, """{"error":"ROOM_NOT_FOUND"}""") })
    }

    @Test
    fun `erreurs serveur, timeout et reseau`() = runTest {
        assertEquals(GameError.SERVER, errorOf { throw httpError(502, "Bad gateway") })
        assertEquals(GameError.UNKNOWN, errorOf { throw httpError(418, "pas du json") })
        assertEquals(GameError.TIMEOUT, errorOf { throw SocketTimeoutException() })
        assertEquals(GameError.NETWORK, errorOf { throw IOException("unreachable") })
        assertEquals(GameError.UNKNOWN, errorOf { throw IllegalStateException() })
    }

    @Test
    fun `un appel reussi renvoie sa valeur`() = runTest {
        assertEquals(42, apiCall(gson) { 42 }.getOrThrow())
    }

    @Test
    fun `orThrow leve une HttpException si le code n'est pas 2xx`() {
        Response.success(Unit).orThrow()
        val failure = runCatching {
            Response.error<Unit>(403, """{"error":"NOT_HOST"}""".toResponseBody(null)).orThrow()
        }.exceptionOrNull()
        assertTrue(failure is HttpException)
        assertEquals(GameError.NOT_HOST, failure!!.toGameException(gson).error)
    }
}
