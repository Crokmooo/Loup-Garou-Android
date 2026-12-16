package fr.lynx.loupgarou.ui

import fr.lynx.loupgarou.data.PartieRepository
import fr.lynx.loupgarou.domain.model.Camp
import fr.lynx.loupgarou.domain.model.Death
import fr.lynx.loupgarou.domain.model.DeathCause
import fr.lynx.loupgarou.domain.model.Partie
import fr.lynx.loupgarou.domain.model.Phase
import fr.lynx.loupgarou.domain.model.PlayerAction
import fr.lynx.loupgarou.domain.model.Role
import fr.lynx.loupgarou.domain.model.RoomStatus
import fr.lynx.loupgarou.domain.model.VoteOutcome
import fr.lynx.loupgarou.domain.usecase.LeaveRoomUseCase
import fr.lynx.loupgarou.domain.usecase.ObserveGameStateUseCase
import fr.lynx.loupgarou.domain.usecase.ObserveHistoriqueUseCase
import fr.lynx.loupgarou.domain.usecase.RecordFinishedGameUseCase
import fr.lynx.loupgarou.domain.usecase.SendActionUseCase
import fr.lynx.loupgarou.ui.fin.FinEvent
import fr.lynx.loupgarou.ui.fin.FinViewModel
import fr.lynx.loupgarou.ui.fin.toFinUiState
import fr.lynx.loupgarou.ui.historique.HistoriqueViewModel
import fr.lynx.loupgarou.ui.historique.toHistoriqueUiState
import fr.lynx.loupgarou.util.FakeGameRepository
import fr.lynx.loupgarou.util.MainDispatcherRule
import fr.lynx.loupgarou.util.gameState
import fr.lynx.loupgarou.util.player
import fr.lynx.loupgarou.util.text
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import java.time.ZoneOffset

class FinEtHistoriqueViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val me = player("max", role = Role.SEER)
    private val wolf = player("hugo", role = Role.WEREWOLF, alive = false)
    private val ended = gameState(
        me, listOf(me, wolf),
        status = RoomStatus.ENDED, phase = Phase.ENDED, day = 3, winner = Camp.VILLAGE,
        deaths = listOf(Death(2, "hugo", Role.WEREWOLF, DeathCause.VOTED)),
        votes = listOf(VoteOutcome(1, null, 0), VoteOutcome(2, "hugo", 3)),
    )

    @Test
    fun `fin de partie - vainqueur, roles reveles et resume`() {
        val ui = ended.toFinUiState()
        assertEquals("Victoire !", ui.title?.text())
        assertEquals("Les villageois ont gagné", ui.subtitle?.text())
        assertEquals(listOf("Max · Voyante · en vie", "Hugo · Loup-Garou · éliminé"), ui.rows.map { it.text.text() })
        assertEquals("3 nuits · 2 votes du village", ui.summary.first().text())
        assertEquals("Jour 2 : Hugo (Loup-Garou) a été éliminé par le village", ui.summary[1].text())

        assertEquals("Défaite…", ended.copy(winner = Camp.WOLVES).toFinUiState().title?.text())
    }

    @Test
    fun `la partie est enregistree une seule fois, rejouer et quitter`() = runTest {
        val game = FakeGameRepository().apply { state.value = ended }
        val parties = mock<PartieRepository>()
        val vm = FinViewModel(ObserveGameStateUseCase(game), RecordFinishedGameUseCase(parties), SendActionUseCase(game), LeaveRoomUseCase(game))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        game.state.value = ended.copy(narration = "autre message") // même partie : pas de doublon
        verify(parties, times(1)).record(any())
        assertEquals("Victoire !", vm.state.value.title?.text())

        vm.replay()
        assertEquals(listOf<PlayerAction>(PlayerAction.Restart), game.sent)

        vm.backHome()
        assertEquals(FinEvent.BackHome, vm.events.first())
        assertTrue(game.left)
    }

    @Test
    fun `historique - statistiques et lignes formatees`() = runTest {
        val parties = listOf(
            Partie("g2", 1_731_369_600_000, Role.WEREWOLF, won = true),  // 12/11/2024 UTC
            Partie("g1", 1_731_196_800_000, Role.SEER, won = false),     // 10/11/2024 UTC
        )
        val ui = parties.toHistoriqueUiState(ZoneOffset.UTC)
        assertEquals(2, ui.played)
        assertEquals(1, ui.wins)
        assertEquals(listOf("12/11 · Loup-Garou · Victoire", "10/11 · Voyante · Défaite"), ui.items.map { it.text.text() })

        val repository = mock<PartieRepository> { on { this.parties } doReturn flowOf(parties) }
        val vm = HistoriqueViewModel(ObserveHistoriqueUseCase(repository))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        assertEquals(2, vm.state.value.items.size)
    }
}
