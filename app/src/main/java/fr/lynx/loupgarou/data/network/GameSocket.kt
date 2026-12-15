package fr.lynx.loupgarou.data.network

import fr.lynx.loupgarou.domain.model.Session
import kotlinx.coroutines.flow.Flow

/** Ce qui arrive sur la connexion temps réel. */
sealed interface SocketFrame {
    data object Opened : SocketFrame
    data class Message(val text: String) : SocketFrame
    data class Closed(val code: Int) : SocketFrame
    /** [httpCode] = 401 quand le serveur ne reconnaît plus la session. */
    data class Failed(val error: Throwable, val httpCode: Int?) : SocketFrame
}

interface GameSocket {
    /** Flux froid : ouvre la connexion à la collecte et la ferme à l'annulation. Se termine à la fermeture. */
    fun connect(session: Session): Flow<SocketFrame>

    fun send(text: String): Boolean
}
