package fr.lynx.loupgarou.ui

import fr.lynx.loupgarou.domain.model.ConnectionStatus
import fr.lynx.loupgarou.domain.model.GameError
import fr.lynx.loupgarou.domain.model.GameException
import fr.lynx.loupgarou.domain.model.Phase
import fr.lynx.loupgarou.domain.model.PlayerAction
import fr.lynx.loupgarou.domain.model.RoomStatus
import fr.lynx.loupgarou.domain.usecase.AddBotsUseCase
import fr.lynx.loupgarou.domain.usecase.LeaveRoomUseCase
import fr.lynx.loupgarou.domain.usecase.ObserveConnectionUseCase
import fr.lynx.loupgarou.domain.usecase.ObserveGameStateUseCase
import fr.lynx.loupgarou.domain.usecase.SendActionUseCase
import fr.lynx.loupgarou.domain.usecase.StartGameUseCase
import fr.lynx.loupgarou.ui.lobby.LobbyEvent
import fr.lynx.loupgarou.ui.lobby.LobbyViewModel
import fr.lynx.loupgarou.ui.lobby.toLobbyUiState
import fr.lynx.loupgarou.util.FakeGameRepository
import fr.lynx.loupgarou.util.MainDispatcherRule
import fr.lynx.loupgarou.util.gameState
import fr.lynx.loupgarou.util.player
import fr.lynx.loupgarou.util.text
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LobbyViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val host = player("max", isHost = true)
    private val others = (1..5).map { player("p$it", ready = true) }

    private fun lobby(me: fr.lynx.loupgarou.domain.model.Player, players: List<fr.lynx.loupgarou.domain.model.Player>) =
        gameState(me, players, status = RoomStatus.LOBBY, phase = Phase.LOBBY, day = 0)

    @Test
    fun `l'hote peut lancer quand le minimum est atteint et tout le monde pret`() {
        val ui = lobby(host, listOf(host) + others).toLobbyUiState(ConnectionStatus.CONNECTED)
        assertTrue(ui.canStart)
        assertEquals("6 joueurs", "${ui.playerCount} joueurs")
        assertEquals("★ Hôte", ui.players.first().caption?.text())
        assertEquals("Max", ui.players.first().name)
        assertTrue(ui.players.first().isMe)
        assertEquals("✓ Prêt", ui.players[1].caption?.text())
        assertTrue(ui.compositionSummary?.text().orEmpty().contains("loup"))
        assertEquals("Nuit 0:30 / rôle · Débat 2:00 · Vote 1:00", ui.durationsSummary?.text())
    }

    @Test
    fun `il manque des joueurs ou des joueurs ne sont pas prets`() {
        val few = lobby(host, listOf(host) + others.take(3)).toLobbyUiState(ConnectionStatus.CONNECTED)
        assertFalse(few.canStart)
        assertEquals("Encore 2 joueurs pour pouvoir lancer.", few.hint?.text())

        val notReady = lobby(host, listOf(host) + others.dropLast(1) + player("lent"))
            .toLobbyUiState(ConnectionStatus.CONNECTED)
        assertFalse(notReady.canStart)
        assertEquals("En attente que tout le monde soit prêt.", notReady.hint?.text())
    }

    @Test
    fun `un invite ne peut pas lancer et voit son statut pret`() {
        val me = others.first()
        val ui = lobby(me, listOf(host) + others).toLobbyUiState(ConnectionStatus.CONNECTING)
        assertFalse(ui.isHost)
        assertFalse(ui.canStart)
        assertTrue(ui.iAmReady)
        assertTrue(ui.reconnecting)
        assertFalse(ui.canAddBot)
    }

    @Test
    fun `actions du lobby envoyees au serveur`() = runTest {
        val game = FakeGameRepository()
        game.state.value = lobby(others.first(), listOf(host) + others)
        val vm = LobbyViewModel(
            ObserveGameStateUseCase(game), ObserveConnectionUseCase(game), SendActionUseCase(game),
            StartGameUseCase(game), AddBotsUseCase(game), LeaveRoomUseCase(game),
        )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        assertEquals("K7P2Q", vm.state.value.roomCode)
        vm.toggleReady()
        vm.kick("p2")
        assertEquals(listOf(PlayerAction.SetReady(false), PlayerAction.Kick("p2")), game.sent)

        game.startResult = Result.failure(GameException(GameError.PLAYERS_NOT_READY))
        vm.start()
        assertEquals("Tous les joueurs ne sont pas prêts.", vm.state.value.error?.text())
        vm.dismissError()
        assertEquals(null, vm.state.value.error)

        vm.addBot()
        assertEquals(1, game.botsAdded)

        vm.leave()
        assertEquals(LobbyEvent.Left, vm.events.first())
        assertTrue(game.left)
    }
}
