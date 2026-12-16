package fr.lynx.loupgarou.ui

import fr.lynx.loupgarou.domain.model.ActionKind
import fr.lynx.loupgarou.domain.model.AvailableAction
import fr.lynx.loupgarou.domain.model.ChatMessage
import fr.lynx.loupgarou.domain.model.Death
import fr.lynx.loupgarou.domain.model.DeathCause
import fr.lynx.loupgarou.domain.model.Phase
import fr.lynx.loupgarou.domain.model.PlayerAction
import fr.lynx.loupgarou.domain.model.Role
import fr.lynx.loupgarou.domain.model.Vote
import fr.lynx.loupgarou.domain.usecase.LeaveRoomUseCase
import fr.lynx.loupgarou.domain.usecase.ObserveGameStateUseCase
import fr.lynx.loupgarou.domain.usecase.SendActionUseCase
import fr.lynx.loupgarou.ui.jour.DayMode
import fr.lynx.loupgarou.ui.jour.DaySelection
import fr.lynx.loupgarou.ui.jour.JourEvent
import fr.lynx.loupgarou.ui.jour.JourViewModel
import fr.lynx.loupgarou.ui.jour.toJourUiState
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

class JourViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val me = player("max", isHost = true, role = Role.VILLAGER)
    private val tom = player("tom", alive = false, role = Role.VILLAGER)
    private val others = listOf(player("hugo"), player("ines"), player("lea"))
    private val players = listOf(me, tom) + others
    private val nightDeath = Death(day = 2, playerId = "tom", role = Role.VILLAGER, cause = DeathCause.DEVOURED)

    private val game = FakeGameRepository()

    private fun TestScope.viewModel(): JourViewModel {
        val vm = JourViewModel(ObserveGameStateUseCase(game), SendActionUseCase(game), LeaveRoomUseCase(game))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return vm
    }

    @Test
    fun `annonce des morts de la nuit avec leur role`() {
        val ui = gameState(me, players, phase = Phase.DAY_ANNOUNCE, day = 2, deaths = listOf(nightDeath))
            .toJourUiState(DaySelection())
        assertEquals(DayMode.ANNOUNCE, ui.mode)
        assertEquals(listOf("Tom a été dévoré par les loups-garous. C'était un villageois."), ui.announcements.map { it.text() })
        assertTrue(ui.cells.first { it.id == "tom" }.dimmed)
    }

    @Test
    fun `debat - l'hote peut passer au vote`() = runTest {
        game.state.value = gameState(me, players, phase = Phase.DAY_DEBATE, day = 2)
        val vm = viewModel()
        assertTrue(vm.state.value.canSkipDebate)
        vm.skipDebate()
        assertEquals(listOf<PlayerAction>(PlayerAction.SkipDebate), game.sent)
    }

    @Test
    fun `vote en direct - decompte, meneur et envoi du vote`() = runTest {
        game.state.value = gameState(
            me, players, phase = Phase.DAY_VOTE, day = 2,
            action = AvailableAction(ActionKind.DAY_VOTE, listOf("hugo", "ines", "lea")),
            dayVotes = listOf(Vote("ines", "hugo"), Vote("lea", "hugo"), Vote("hugo", "ines")),
        )
        val vm = viewModel()
        val entries = vm.state.value.voteEntries
        assertEquals(listOf("hugo", "ines", "lea", "max"), entries.map { it.id })
        assertEquals(2, entries.first().votes)
        assertTrue(entries.first().leading)
        assertFalse(entries.first { it.id == "max" }.selectable) // on ne vote pas contre soi

        vm.select("hugo")
        assertEquals("Voter contre Hugo", vm.state.value.confirmLabel?.text())
        vm.confirm()
        assertEquals(listOf<PlayerAction>(PlayerAction.DayVote("hugo")), game.sent)
    }

    @Test
    fun `second vote limite aux ex-aequo`() {
        val ui = gameState(
            me, players, phase = Phase.DAY_VOTE,
            action = AvailableAction(ActionKind.DAY_VOTE, listOf("hugo", "ines")),
            voteCandidates = listOf("hugo", "ines"),
        ).toJourUiState(DaySelection())
        assertEquals(listOf("hugo", "ines"), ui.voteEntries.map { it.id }.sorted())
    }

    @Test
    fun `un mort suit la partie sans pouvoir voter`() {
        val ui = gameState(tom, players, phase = Phase.DAY_VOTE).toJourUiState(DaySelection())
        assertTrue(ui.spectator)
        assertNull(ui.confirmLabel)
    }

    @Test
    fun `le chasseur tire en mourant`() = runTest {
        val hunter = player("max", alive = false, role = Role.HUNTER)
        game.state.value = gameState(
            hunter, listOf(hunter) + others, phase = Phase.HUNTER,
            action = AvailableAction(ActionKind.HUNTER_SHOOT, listOf("hugo", "ines", "lea")),
        )
        val vm = viewModel()
        assertEquals(DayMode.HUNTER_SHOOT, vm.state.value.mode)
        vm.select("ines")
        assertEquals("Tirer sur Ines", vm.state.value.confirmLabel?.text())
        vm.confirm()
        assertEquals(listOf<PlayerAction>(PlayerAction.HunterShoot("ines")), game.sent)

        val waiting = gameState(me, players, phase = Phase.HUNTER).toJourUiState(DaySelection())
        assertEquals(DayMode.HUNTER_WAIT, waiting.mode)
        assertEquals(DayMode.RESULT, gameState(me, players, phase = Phase.DAY_RESULT).toJourUiState(DaySelection()).mode)
    }

    @Test
    fun `chat du debat - messages du jour et envoi nettoye`() = runTest {
        game.state.value = gameState(
            me, players, phase = Phase.DAY_DEBATE, day = 2, chatOpen = true,
            chat = listOf(ChatMessage(1, "ines", "Hugo ment !"), ChatMessage(2, "max", "Je confirme")),
        )
        val vm = viewModel()
        val lines = vm.state.value.chatLines
        assertEquals(listOf("Ines", "Max"), lines.map { it.author })
        assertEquals(listOf(false, true), lines.map { it.mine })
        assertTrue(vm.state.value.canChat)
        assertNull(vm.state.value.chatHint)

        vm.sendChat("   ")
        vm.sendChat("  Hugo   est louche ")
        assertEquals(listOf<PlayerAction>(PlayerAction.SendChat("Hugo est louche")), game.sent)
    }

    @Test
    fun `chat du debat - les morts lisent sans ecrire`() = runTest {
        game.state.value = gameState(
            tom, players, phase = Phase.DAY_DEBATE, chatOpen = false,
            chat = listOf(ChatMessage(1, "ines", "Hugo ment !")),
        )
        val vm = viewModel()
        assertFalse(vm.state.value.canChat)
        assertEquals(1, vm.state.value.chatLines.size)
        assertEquals("Les morts ne parlent pas : tu peux seulement lire.", vm.state.value.chatHint?.text())
        vm.sendChat("Vengeance !")
        assertTrue(game.sent.isEmpty())
    }

    @Test
    fun `pas de chat pendant le vote`() {
        val ui = gameState(me, players, phase = Phase.DAY_VOTE, chatOpen = true).toJourUiState(DaySelection())
        assertFalse(ui.canChat)
        assertNull(ui.chatHint)
    }

    @Test
    fun `quitter la partie`() = runTest {
        val vm = viewModel()
        vm.leave()
        assertEquals(JourEvent.Left, vm.events.first())
    }
}
