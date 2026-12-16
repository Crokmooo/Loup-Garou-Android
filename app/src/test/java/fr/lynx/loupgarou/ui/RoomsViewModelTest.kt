package fr.lynx.loupgarou.ui

import fr.lynx.loupgarou.data.ProfilRepository
import fr.lynx.loupgarou.domain.model.Avatar
import fr.lynx.loupgarou.domain.model.GameError
import fr.lynx.loupgarou.domain.model.GameException
import fr.lynx.loupgarou.domain.model.Profil
import fr.lynx.loupgarou.domain.usecase.CreateRoomUseCase
import fr.lynx.loupgarou.domain.usecase.JoinRoomUseCase
import fr.lynx.loupgarou.domain.usecase.ResumeSessionUseCase
import fr.lynx.loupgarou.ui.rooms.RoomsEvent
import fr.lynx.loupgarou.ui.rooms.RoomsTab
import fr.lynx.loupgarou.ui.rooms.RoomsViewModel
import fr.lynx.loupgarou.util.FakeGameRepository
import fr.lynx.loupgarou.util.MainDispatcherRule
import fr.lynx.loupgarou.util.text
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class RoomsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val game = FakeGameRepository()
    private val profils = mock<ProfilRepository> { on { profil } doReturn flowOf(Profil("Max", Avatar("s", null))) }

    private fun viewModel() = RoomsViewModel(
        CreateRoomUseCase(game, profils),
        JoinRoomUseCase(game, profils),
        ResumeSessionUseCase(game),
    )

    @Test
    fun `reconnexion automatique si une partie est en cours`() = runTest {
        game.resumeResult = Result.success(FakeGameRepository.SESSION)
        val vm = viewModel()
        assertEquals(RoomsEvent.EnterRoom, vm.events.first())
        assertFalse(vm.state.value.resuming)
    }

    @Test
    fun `changer le nombre de joueurs recalcule la composition proposee`() {
        val vm = viewModel()
        vm.onPlayerCountChange(12)
        val state = vm.state.value
        assertEquals(12, state.playerCount)
        assertEquals(12, state.composition.total)
        assertEquals(3, state.composition.werewolves)
        assertTrue(state.isSuggestedComposition)
    }

    @Test
    fun `la composition est modifiable et validee`() {
        val vm = viewModel()
        vm.onPlayerCountChange(6)
        vm.changeWerewolves(+2)
        assertNotNull(vm.state.value.compositionError)
        assertFalse(vm.state.value.canCreate)
        vm.resetComposition()
        assertNull(vm.state.value.compositionError)

        vm.toggleHunter()
        assertTrue(vm.state.value.composition.hunter)
        assertEquals(6, vm.state.value.composition.total)
        vm.toggleSeer(); vm.toggleWitch()
        assertFalse(vm.state.value.isSuggestedComposition)
    }

    @Test
    fun `creer une room envoie les reglages choisis`() = runTest {
        val vm = viewModel()
        vm.onPlayerCountChange(10)
        vm.onNightSecondsChange(20)
        vm.onDebateSecondsChange(90)
        vm.onVoteSecondsChange(45)
        vm.create()
        assertEquals(RoomsEvent.EnterRoom, vm.events.first())
        val settings = game.createdWith!!
        assertEquals(10, settings.maxPlayers)
        assertEquals(20, settings.nightSeconds)
        assertEquals(90, settings.debateSeconds)
        assertEquals(45, settings.voteSeconds)
    }

    @Test
    fun `rejoindre - code normalise et erreur room pleine affichee`() {
        game.joinResult = Result.failure(GameException(GameError.ROOM_FULL))
        val vm = viewModel()
        vm.selectTab(RoomsTab.REJOINDRE)
        vm.onCodeChange("k7p")
        assertFalse(vm.state.value.canJoin)
        vm.onCodeChange("k7p2q")
        assertEquals("K7P2Q", vm.state.value.code)
        vm.join()
        assertEquals("Cette room est pleine.", vm.state.value.error?.text())
        assertFalse(vm.state.value.canRetry)
    }

    @Test
    fun `pas de reseau - bouton reessayer qui rejoue l'action`() = runTest {
        game.joinResult = Result.failure(GameException(GameError.NETWORK))
        val vm = viewModel()
        vm.onCodeChange("K7P2Q")
        vm.join()
        assertTrue(vm.state.value.canRetry)

        game.joinResult = Result.success(FakeGameRepository.SESSION)
        vm.retry()
        assertEquals(RoomsEvent.EnterRoom, vm.events.first())
        assertNull(vm.state.value.error)
    }
}
