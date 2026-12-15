package fr.lynx.loupgarou.data.repository

import fr.lynx.loupgarou.data.AvatarRepository
import fr.lynx.loupgarou.data.network.AvatarApiService
import fr.lynx.loupgarou.data.network.DICEBEAR_URL
import fr.lynx.loupgarou.domain.model.Avatar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import javax.inject.Inject
import javax.inject.Named
import kotlin.random.Random

class DiceBearAvatarRepository @Inject constructor(
    private val api: AvatarApiService,
    @param:Named(DICEBEAR_URL) private val baseUrl: String,
) : AvatarRepository {

    /** Remplaçable en test pour obtenir des graines déterministes. */
    internal var random: Random = Random.Default

    override suspend fun suggestAvatars(count: Int): List<Avatar> {
        val seeds = List(count) { "loup-${random.nextInt(1_000_000)}" }
        return if (isApiReachable(seeds.first())) {
            seeds.map { Avatar(it, urlFor(it)) }
        } else {
            // Avatar par défaut : l'UI dessine une pastille avec l'initiale du pseudo.
            seeds.map { Avatar(it, null) }
        }
    }

    fun urlFor(seed: String): String = "${baseUrl.trimEnd('/')}/$STYLE/png?seed=$seed&size=$SIZE"

    private suspend fun isApiReachable(seed: String): Boolean = try {
        withTimeout(PROBE_TIMEOUT_MS) { api.avatar(STYLE, seed, PROBE_SIZE).close() }
        true
    } catch (timeout: TimeoutCancellationException) {
        false
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        false
    }

    companion object {
        const val STYLE = "adventurer"
        const val SIZE = 128
        private const val PROBE_SIZE = 16
        private const val PROBE_TIMEOUT_MS = 4_000L
    }
}
