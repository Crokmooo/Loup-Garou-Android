package fr.lynx.loupgarou.ui

import fr.lynx.loupgarou.domain.model.ActionKind
import fr.lynx.loupgarou.domain.model.AvailableAction
import fr.lynx.loupgarou.domain.model.Phase
import fr.lynx.loupgarou.domain.model.PlayerAction
import fr.lynx.loupgarou.domain.model.Role
import fr.lynx.loupgarou.domain.model.SeerResult
import fr.lynx.loupgarou.domain.model.Vote
import fr.lynx.loupgarou.domain.model.WitchInfo
import fr.lynx.loupgarou.domain.usecase.LeaveRoomUseCase
import fr.lynx.loupgarou.domain.usecase.ObserveGameStateUseCase
import fr.lynx.loupgarou.domain.usecase.SendActionUseCase
import fr.lynx.loupgarou.ui.nuit.NightMode
import fr.lynx.loupgarou.ui.nuit.NightSelection
import fr.lynx.loupgarou.ui.nuit.NuitEvent
import fr.lynx.loupgarou.ui.nuit.NuitViewModel
import fr.lynx.loupgarou.ui.nuit.toNuitUiState
import fr.lynx.loupgarou.util.FakeGameRepository
import fr.lynx.loupgarou.util.MainDispatcherRule
import fr.lynx.loupgarou.util.gameState
import fr.lynx.loupgarou.util.player
import fr.lynx.loupgarou.util.text
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class NuitViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val wolf = player("max", role = Role.WEREWOLF)
    private val wolf2 = player("hugo", role = Role.WEREWOLF)
    private val seer = player("lea", role = Role.SEER)
    private val witch = player("ines", role = Role.WITCH)
    private val villager = player("tom", role = Role.VILLAGER)
    private val everyone = listOf(wolf, wolf2, seer, witch, villager)

    /** Vue « villageois » : les rôles des autres sont cachés. */
    private fun hidden(meId: String) = everyone.map { if (it.id == meId) it else it.copy(role = null) }

    private val game = FakeGameRepository()

    private fun TestScope.viewModel(): NuitViewModel {
        val vm = NuitViewModel(ObserveGameStateUseCase(game), SendActionUseCase(game), LeaveRoomUseCase(game))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return vm
    }

    @Test
    fun `premiere nuit - revelation du role, les loups voient leur meute`() {
        val wolfView = everyone.map { if (it.role == Role.WEREWOLF) it else it.copy(role = null) }
        val ui = gameState(wolf, wolfView, phase = Phase.NIGHT_INTRO).toNuitUiState(NightSelection())
        assertEquals(NightMode.INTRO, ui.mode)
        assertEquals(Role.WEREWOLF, ui.role)
        assertEquals(listOf("Hugo"), ui.teammates)
        assertTrue(ui.cells.isEmpty())
    }

    @Test
    fun `un villageois dort pendant le tour des loups`() {
        val ui = gameState(villager, hidden("tom")).toNuitUiState(NightSelection())
        assertEquals(NightMode.SLEEPING, ui.mode)
        assertTrue(ui.teammates.isEmpty())
        assertNull(ui.confirmLabel)
    }

    @Test
    fun `un joueur mort observe en spectateur`() {
        val dead = villager.copy(alive = false)
        val ui = gameState(dead, listOf(wolf, dead)).toNuitUiState(NightSelection())
        assertEquals(NightMode.DEAD, ui.mode)
    }

    @Test
    fun `vote des loups - selection, decompte et envoi`() = runTest {
        game.state.value = gameState(
            wolf, everyone,
            action = AvailableAction(ActionKind.WOLF_VOTE, listOf("lea", "ines", "tom")),
            wolfVotes = listOf(Vote("hugo", "tom")),
        )
        val vm = viewModel()
        assertEquals(NightMode.WOLVES, vm.state.value.mode)
        assertEquals("🐺 × 1", vm.state.value.cells.first { it.id == "tom" }.caption?.text())
        assertFalse(vm.state.value.canConfirm)

        vm.select("hugo") // un loup n'est pas une cible
        assertNull(vm.state.value.selectedId)
        vm.select("tom")
        assertEquals("Dévorer Tom", vm.state.value.confirmLabel?.text())
        vm.confirm()
        assertEquals(listOf(PlayerAction.WolfVote("tom")), game.sent)
    }

    @Test
    fun `voyante - sonde un joueur puis voit le resultat`() = runTest {
        game.state.value = gameState(
            seer, hidden("lea"), phase = Phase.NIGHT_SEER,
            action = AvailableAction(ActionKind.SEER_LOOK, listOf("max", "hugo", "ines", "tom")),
        )
        val vm = viewModel()
        vm.select("max")
        assertEquals("Sonder Max", vm.state.value.confirmLabel?.text())
        vm.confirm()
        assertEquals(listOf(PlayerAction.SeerLook("max")), game.sent)

        // Comme le serveur : le sondage fait passer directement à la phase de la sorcière.
        game.state.value = gameState(
            seer, hidden("lea"), phase = Phase.NIGHT_WITCH,
            seerResults = listOf(SeerResult(1, "max", Role.WEREWOLF)),
        )
        assertEquals(NightMode.SEER, vm.state.value.mode)
        assertEquals("Max est Loup-Garou.", vm.state.value.info?.text())
        assertEquals("Loup-Garou", vm.state.value.cells.first { it.id == "max" }.caption)
        assertFalse(vm.state.value.canConfirm)
    }

    @Test
    fun `voyante - le resultat de la veille ne reste pas affiche la nuit suivante`() {
        val ui = gameState(
            seer, hidden("lea"), phase = Phase.NIGHT_WOLVES, day = 2,
            seerResults = listOf(SeerResult(1, "max", Role.WEREWOLF)),
        ).toNuitUiState(NightSelection())
        assertEquals(NightMode.SLEEPING, ui.mode)
    }

    @Test
    fun `sorciere - potion de vie et potion de mort`() = runTest {
        game.state.value = gameState(
            witch, hidden("ines"), phase = Phase.NIGHT_WITCH,
            action = AvailableAction(ActionKind.WITCH, listOf("max", "hugo", "lea", "tom")),
            witch = WitchInfo(victimId = "tom", hasLifePotion = true, hasDeathPotion = true),
        )
        val vm = viewModel()
        val ui = vm.state.value
        assertEquals(NightMode.WITCH, ui.mode)
        assertEquals("Les loups ont attaqué Tom.", ui.info?.text())
        assertTrue(ui.witch!!.canSave)
        assertFalse(ui.canConfirm)

        vm.toggleSave()
        vm.select("max")
        assertTrue(vm.state.value.canConfirm)
        vm.confirm()
        vm.skipWitch()
        assertEquals(
            listOf(PlayerAction.Witch(save = true, killTargetId = "max"), PlayerAction.Witch(save = false, killTargetId = null)),
            game.sent,
        )
    }

    @Test
    fun `la selection est remise a zero a l'etape suivante`() = runTest {
        game.state.value = gameState(wolf, everyone, action = AvailableAction(ActionKind.WOLF_VOTE, listOf("tom")))
        val vm = viewModel()
        vm.select("tom")
        game.state.value = gameState(wolf, everyone, day = 2, action = AvailableAction(ActionKind.WOLF_VOTE, listOf("tom")))
        assertNull(vm.state.value.selectedId)
    }

    @Test
    fun `quitter la partie`() = runTest {
        val vm = viewModel()
        vm.leave()
        assertEquals(NuitEvent.Left, vm.events.first())
    }
}
