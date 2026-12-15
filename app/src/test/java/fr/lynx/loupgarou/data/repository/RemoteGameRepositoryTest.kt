package fr.lynx.loupgarou.data.repository

import com.google.gson.Gson
import fr.lynx.loupgarou.data.ProfilRepository
import fr.lynx.loupgarou.data.network.GameApiService
import fr.lynx.loupgarou.data.network.GameSocket
import fr.lynx.loupgarou.data.network.SocketFrame
import fr.lynx.loupgarou.data.network.dto.SessionDto
import fr.lynx.loupgarou.domain.model.Avatar
import fr.lynx.loupgarou.domain.model.ConnectionStatus
import fr.lynx.loupgarou.domain.model.GameError
import fr.lynx.loupgarou.domain.model.GameEvent
import fr.lynx.loupgarou.domain.model.GameException
import fr.lynx.loupgarou.domain.model.PlayerAction
import fr.lynx.loupgarou.domain.model.Profil
import fr.lynx.loupgarou.domain.model.Session
import fr.lynx.loupgarou.util.defaultSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/** Faux WebSocket : le test pousse les trames reçues « du serveur ». */
private class FakeGameSocket : GameSocket {
    val incoming = Channel<SocketFrame>(Channel.UNLIMITED)
    val sent = mutableListOf<String>()
    var accepting = true
    var connections = 0

    override fun connect(session: Session): Flow<SocketFrame> = flow {
        connections++
        emit(SocketFrame.Opened)
        for (frame in incoming) {
            emit(frame)
            if (frame is SocketFrame.Closed || frame is SocketFrame.Failed) return@flow
        }
    }

    override fun send(text: String): Boolean = accepting.also { if (it) sent += text }
}

@OptIn(ExperimentalCoroutinesApi::class)
class RemoteGameRepositoryTest {

    private val gson = Gson()
    private val profil = Profil("Max", Avatar("seed", null))
    private val sessionDto = SessionDto("K7P2Q", "p1", "tok", "LOBBY", true)
    private val session = Session("K7P2Q", "p1", "tok")
    private val socket = FakeGameSocket()
    private val profils = mock<ProfilRepository>()

    private val stateJson = """
        {"type":"STATE","state":{"roomCode":"K7P2Q","status":"LOBBY","phase":"LOBBY","day":0,"remainingMs":null,
         "settings":{"maxPlayers":8,"composition":{"WEREWOLF":2}},"you":{"id":"p1","isHost":true},
         "players":[{"id":"p1","name":"Max","isHost":true,"connected":true}]}}
    """.trimIndent()

    private fun TestScope.repository(api: GameApiService) = RemoteGameRepository(
        api = api,
        socket = socket,
        profilRepository = profils,
        gson = gson,
        clock = { 1_000L },
        scope = backgroundScope,
    )

    private fun httpError(code: Int, error: String) = HttpException(
        Response.error<Any>(code, """{"error":"$error"}""".toResponseBody("application/json".toMediaType()))
    )

    @Test
    fun `creer une room ouvre la session et recoit l'etat en temps reel`() = runTest {
        val api = mock<GameApiService> { onBlocking { createRoom(any()) } doReturn sessionDto }
        val repository = repository(api)

        val result = repository.createRoom(profil, defaultSettings)
        runCurrent()

        assertEquals(session, result.getOrThrow())
        assertEquals(session, repository.session.value)
        assertEquals(ConnectionStatus.CONNECTED, repository.connection.value)
        verify(profils).saveSession(session)

        socket.incoming.send(SocketFrame.Message(stateJson))
        runCurrent()
        val state = repository.state.value
        assertNotNull(state)
        assertEquals("Max", state!!.players.single().name)
    }

    @Test
    fun `room pleine - erreur metier et pas de session`() = runTest {
        val api = mock<GameApiService> { onBlocking { joinRoom(any(), any()) } doSuspendableAnswer { throw httpError(409, "ROOM_FULL") } }
        val repository = repository(api)

        val result = repository.joinRoom("k7p2q", profil)

        assertEquals(GameError.ROOM_FULL, (result.exceptionOrNull() as GameException).error)
        assertNull(repository.session.value)
        assertEquals(0, socket.connections)
    }

    @Test
    fun `serveur injoignable - erreur reseau`() = runTest {
        val api = mock<GameApiService> { onBlocking { joinRoom(any(), any()) } doSuspendableAnswer { throw IOException() } }
        val result = repository(api).joinRoom("K7P2Q", profil)
        assertEquals(GameError.NETWORK, (result.exceptionOrNull() as GameException).error)
    }

    @Test
    fun `exclusion - la session est fermee et l'evenement emis`() = runTest {
        val api = mock<GameApiService> { onBlocking { createRoom(any()) } doReturn sessionDto }
        val repository = repository(api)
        val events = mutableListOf<GameEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repository.events.toList(events) }

        repository.createRoom(profil, defaultSettings)
        runCurrent()
        socket.incoming.send(SocketFrame.Message("""{"type":"KICKED"}"""))
        runCurrent()

        assertNull(repository.session.value)
        assertEquals(listOf<GameEvent>(GameEvent.Kicked), events)
        verify(profils).clearSession()
    }

    @Test
    fun `session refusee par le WebSocket - room fermee`() = runTest {
        val api = mock<GameApiService> { onBlocking { createRoom(any()) } doReturn sessionDto }
        val repository = repository(api)
        repository.createRoom(profil, defaultSettings)
        runCurrent()

        socket.incoming.send(SocketFrame.Failed(IOException(), httpCode = 401))
        runCurrent()

        assertNull(repository.session.value)
        assertEquals(ConnectionStatus.DISCONNECTED, repository.connection.value)
    }

    @Test
    fun `coupure reseau - reconnexion automatique`() = runTest {
        val api = mock<GameApiService> { onBlocking { createRoom(any()) } doReturn sessionDto }
        val repository = repository(api)
        repository.createRoom(profil, defaultSettings)
        runCurrent()

        socket.incoming.send(SocketFrame.Failed(IOException("coupure"), httpCode = null))
        runCurrent()
        assertEquals(ConnectionStatus.DISCONNECTED, repository.connection.value)

        testScheduler.advanceTimeBy(1_100)
        runCurrent()
        assertEquals(2, socket.connections)
        assertEquals(ConnectionStatus.CONNECTED, repository.connection.value)
    }

    @Test
    fun `erreur d'action renvoyee par le serveur`() = runTest {
        val api = mock<GameApiService> { onBlocking { createRoom(any()) } doReturn sessionDto }
        val repository = repository(api)
        repository.createRoom(profil, defaultSettings)
        runCurrent()

        socket.incoming.send(SocketFrame.Message("""{"type":"ERROR","error":"NOT_HOST"}"""))
        val event = repository.events.first()
        assertEquals(GameEvent.ActionRejected(GameError.NOT_HOST), event)
    }

    @Test
    fun `envoyer une action passe par le WebSocket`() = runTest {
        val repository = repository(mock())
        repository.send(PlayerAction.DayVote("p2"))
        assertEquals(listOf("""{"type":"DAY_VOTE","targetId":"p2"}"""), socket.sent)
    }

    @Test
    fun `action impossible sans connexion`() = runTest {
        val repository = repository(mock())
        socket.accepting = false
        val events = mutableListOf<GameEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { repository.events.toList(events) }
        repository.send(PlayerAction.SkipDebate)
        assertEquals(listOf<GameEvent>(GameEvent.ActionRejected(GameError.NETWORK)), events)
    }

    @Test
    fun `reprise de session - la room n'existe plus`() = runTest {
        val api = mock<GameApiService> {
            onBlocking { session(any(), any()) } doSuspendableAnswer { throw httpError(404, "ROOM_NOT_FOUND") }
        }
        val profils = this@RemoteGameRepositoryTest.profils
        org.mockito.kotlin.whenever(profils.activeSession()).thenReturn(session)
        val repository = repository(api)

        val result = repository.resumeSession()

        assertTrue(result.isSuccess)
        assertNull(result.getOrNull())
        verify(profils).clearSession()
    }

    @Test
    fun `reprise de session - la partie continue`() = runTest {
        val api = mock<GameApiService> { onBlocking { session(any(), any()) } doReturn sessionDto }
        org.mockito.kotlin.whenever(profils.activeSession()).thenReturn(session)
        val repository = repository(api)

        assertEquals(session, repository.resumeSession().getOrNull())
        runCurrent()
        assertEquals(1, socket.connections)
    }

    @Test
    fun `reprise de session - pas de reseau`() = runTest {
        val api = mock<GameApiService> { onBlocking { session(any(), any()) } doSuspendableAnswer { throw IOException() } }
        org.mockito.kotlin.whenever(profils.activeSession()).thenReturn(session)
        val result = repository(api).resumeSession()
        assertEquals(GameError.NETWORK, (result.exceptionOrNull() as GameException).error)
    }

    @Test
    fun `quitter la room previent le serveur et oublie la session`() = runTest {
        val api = mock<GameApiService> {
            onBlocking { createRoom(any()) } doReturn sessionDto
            onBlocking { leaveRoom(any(), any()) } doReturn Response.success(Unit)
        }
        val repository = repository(api)
        repository.createRoom(profil, defaultSettings)
        runCurrent()

        repository.leaveRoom()

        assertNull(repository.session.value)
        verify(api).leaveRoom("K7P2Q", "Bearer tok")
        verify(profils).clearSession()
    }

    @Test
    fun `lancer la partie sans session est refuse`() = runTest {
        val result = repository(mock()).startGame()
        assertEquals(GameError.UNAUTHORIZED, (result.exceptionOrNull() as GameException).error)
    }

    @Test
    fun `lancer la partie - erreur hote`() = runTest {
        val api = mock<GameApiService> {
            onBlocking { createRoom(any()) } doReturn sessionDto
            onBlocking { startGame(any(), any()) } doReturn Response.error(409, """{"error":"PLAYERS_NOT_READY"}""".toResponseBody(null))
            onBlocking { addBots(any(), any(), any()) } doReturn Response.success(Unit)
        }
        val repository = repository(api)
        repository.createRoom(profil, defaultSettings)

        assertEquals(GameError.PLAYERS_NOT_READY, (repository.startGame().exceptionOrNull() as GameException).error)
        assertTrue(repository.addBots(2).isSuccess)
    }
}
