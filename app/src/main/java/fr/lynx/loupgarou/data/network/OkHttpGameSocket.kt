package fr.lynx.loupgarou.data.network

import fr.lynx.loupgarou.domain.model.Session
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import javax.inject.Inject
import javax.inject.Named

class OkHttpGameSocket @Inject constructor(
    private val client: OkHttpClient,
    @param:Named(GAME_SERVER_URL) private val baseUrl: String,
) : GameSocket {

    @Volatile
    private var current: WebSocket? = null

    override fun connect(session: Session): Flow<SocketFrame> = callbackFlow {
        // http -> ws, https -> wss
        val url = baseUrl.trimEnd('/').replaceFirst("http", "ws") +
            "/ws?room=${session.roomCode}&token=${session.token}"
        val listener = object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                trySend(SocketFrame.Opened)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                trySend(SocketFrame.Message(text))
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(code, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                trySend(SocketFrame.Closed(code))
                close()
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                trySend(SocketFrame.Failed(t, response?.code))
                close()
            }
        }
        val webSocket = client.newWebSocket(Request.Builder().url(url).build(), listener)
        current = webSocket
        awaitClose {
            webSocket.close(NORMAL_CLOSURE, null)
            if (current === webSocket) current = null
        }
    }

    override fun send(text: String): Boolean = current?.send(text) ?: false

    private companion object {
        const val NORMAL_CLOSURE = 1000
    }
}
