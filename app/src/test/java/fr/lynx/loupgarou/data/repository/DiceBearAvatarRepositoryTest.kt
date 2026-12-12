package fr.lynx.loupgarou.data.repository

import fr.lynx.loupgarou.data.network.AvatarApiService
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import java.io.IOException
import kotlin.random.Random

class DiceBearAvatarRepositoryTest {

    private val baseUrl = "https://api.dicebear.com/9.x/"

    @Test
    fun `API disponible - des URLs DiceBear sont proposees`() = runTest {
        val api = mock<AvatarApiService> { onBlocking { avatar(any(), any(), any()) } doReturn "png".toResponseBody(null) }
        val repository = DiceBearAvatarRepository(api, baseUrl).apply { random = Random(1) }

        val avatars = repository.suggestAvatars(4)

        assertEquals(4, avatars.size)
        assertEquals(4, avatars.map { it.seed }.toSet().size)
        assertTrue(avatars.all { it.url == "https://api.dicebear.com/9.x/adventurer/png?seed=${it.seed}&size=128" })
    }

    @Test
    fun `API injoignable - avatars par defaut`() = runTest {
        val api = mock<AvatarApiService> {
            onBlocking { avatar(any(), any(), any()) } doSuspendableAnswer { throw IOException("offline") }
        }
        val avatars = DiceBearAvatarRepository(api, baseUrl).suggestAvatars(3)
        assertEquals(3, avatars.size)
        assertTrue(avatars.all { it.url == null })
    }

    @Test
    fun `API trop lente - avatars par defaut apres le timeout`() = runTest {
        val api = mock<AvatarApiService> {
            onBlocking { avatar(any(), any(), any()) } doSuspendableAnswer { awaitCancellation() }
        }
        val avatars = DiceBearAvatarRepository(api, baseUrl).suggestAvatars(2)
        assertTrue(avatars.all { it.url == null })
    }
}
