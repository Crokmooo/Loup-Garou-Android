package fr.lynx.loupgarou.domain

import fr.lynx.loupgarou.data.PartieRepository
import fr.lynx.loupgarou.data.ProfilRepository
import fr.lynx.loupgarou.domain.model.Avatar
import fr.lynx.loupgarou.domain.model.Camp
import fr.lynx.loupgarou.domain.model.GameError
import fr.lynx.loupgarou.domain.model.GameException
import fr.lynx.loupgarou.domain.model.Partie
import fr.lynx.loupgarou.domain.model.Phase
import fr.lynx.loupgarou.domain.model.Profil
import fr.lynx.loupgarou.domain.model.Role
import fr.lynx.loupgarou.domain.model.RoomStatus
import fr.lynx.loupgarou.domain.usecase.CreateRoomUseCase
import fr.lynx.loupgarou.domain.usecase.JoinRoomUseCase
import fr.lynx.loupgarou.domain.usecase.RecordFinishedGameUseCase
import fr.lynx.loupgarou.domain.usecase.SaveProfilUseCase
import fr.lynx.loupgarou.domain.usecase.stats
import fr.lynx.loupgarou.util.FakeGameRepository
import fr.lynx.loupgarou.util.defaultSettings
import fr.lynx.loupgarou.util.gameState
import fr.lynx.loupgarou.util.player
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

class UseCasesTest {

    private val profil = Profil("Max", Avatar("seed", null))

    @Test
    fun `SaveProfil n'ecrit rien si le pseudo est invalide`() = runTest {
        val repository = mock<ProfilRepository>()
        val error = SaveProfilUseCase(repository)("ab", profil.avatar)
        assertEquals(Validation.PseudoError.TOO_SHORT, error)
        verify(repository, never()).saveProfil(any())
    }

    @Test
    fun `SaveProfil enregistre le pseudo nettoye`() = runTest {
        val repository = mock<ProfilRepository>()
        assertNull(SaveProfilUseCase(repository)("  Max  ", profil.avatar))
        verify(repository).saveProfil(Profil("Max", profil.avatar))
    }

    @Test
    fun `JoinRoom refuse un code mal forme sans appel reseau`() = runTest {
        val game = FakeGameRepository()
        val profils = mock<ProfilRepository> { on { profil } doReturn flowOf(profil) }
        val result = JoinRoomUseCase(game, profils)("AB")
        assertEquals(GameError.ROOM_NOT_FOUND, (result.exceptionOrNull() as GameException).error)
        assertNull(game.joinedCode)
    }

    @Test
    fun `JoinRoom normalise le code avant de rejoindre`() = runTest {
        val game = FakeGameRepository()
        val profils = mock<ProfilRepository> { on { profil } doReturn flowOf(profil) }
        assertTrue(JoinRoomUseCase(game, profils)("k7p2q").isSuccess)
        assertEquals("K7P2Q", game.joinedCode)
    }

    @Test
    fun `CreateRoom echoue sans profil`() = runTest {
        val game = FakeGameRepository()
        val profils = mock<ProfilRepository> { on { profil } doReturn flowOf(null) }
        val result = CreateRoomUseCase(game, profils)(defaultSettings)
        assertEquals(GameError.INVALID_NAME, (result.exceptionOrNull() as GameException).error)
        assertNull(game.createdWith)
    }

    @Test
    fun `RecordFinishedGame enregistre victoire ou defaite selon le camp`() = runTest {
        val repository = mock<PartieRepository>()
        val me = player("me", role = Role.SEER)
        val ended = gameState(me, listOf(me), status = RoomStatus.ENDED, phase = Phase.ENDED, winner = Camp.VILLAGE)

        assertTrue(RecordFinishedGameUseCase(repository)(ended, dateMillis = 42L))
        val captor = argumentCaptor<Partie>()
        verify(repository).record(captor.capture())
        assertEquals(Partie("game-1", 42L, Role.SEER, won = true), captor.firstValue)
    }

    @Test
    fun `RecordFinishedGame ignore une partie non terminee`() = runTest {
        val repository = mock<PartieRepository>()
        val me = player("me", role = Role.SEER)
        assertFalse(RecordFinishedGameUseCase(repository)(gameState(me, listOf(me))))
        verify(repository, never()).record(any())
    }

    @Test
    fun `stats compte parties et victoires`() {
        val parties = listOf(
            Partie("1", 0, Role.WEREWOLF, true),
            Partie("2", 0, Role.SEER, false),
            Partie("3", 0, Role.VILLAGER, true),
        )
        val stats = parties.stats()
        assertEquals(3, stats.played)
        assertEquals(2, stats.wins)
    }
}
