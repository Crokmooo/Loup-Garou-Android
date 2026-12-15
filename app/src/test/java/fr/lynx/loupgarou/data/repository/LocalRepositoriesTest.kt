package fr.lynx.loupgarou.data.repository

import fr.lynx.loupgarou.data.local.PartieDao
import fr.lynx.loupgarou.data.local.PartieEntity
import fr.lynx.loupgarou.data.local.ProfilDao
import fr.lynx.loupgarou.data.local.ProfilEntity
import fr.lynx.loupgarou.domain.model.Avatar
import fr.lynx.loupgarou.domain.model.Partie
import fr.lynx.loupgarou.domain.model.Profil
import fr.lynx.loupgarou.domain.model.Role
import fr.lynx.loupgarou.domain.model.Session
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

class LocalProfilRepositoryTest {

    private val stored = ProfilEntity(
        pseudo = "Max",
        avatarSeed = "seed",
        avatarUrl = "https://api.dicebear.com/x.png",
        activeRoomCode = "K7P2Q",
        activePlayerId = "p1",
        activeToken = "tok",
    )

    @Test
    fun `le profil Room est expose en modele domaine`() = runTest {
        val dao = mock<ProfilDao> { on { observe() } doReturn flowOf(stored) }
        val profil = LocalProfilRepository(dao).profil.first()
        assertEquals(Profil("Max", Avatar("seed", "https://api.dicebear.com/x.png")), profil)
    }

    @Test
    fun `aucun profil enregistre`() = runTest {
        val dao = mock<ProfilDao> { on { observe() } doReturn flowOf(null) }
        assertNull(LocalProfilRepository(dao).profil.first())
    }

    @Test
    fun `changer de profil conserve la session en cours`() = runTest {
        val dao = mock<ProfilDao> { onBlocking { get() } doReturn stored }
        LocalProfilRepository(dao).saveProfil(Profil(" Léa ", Avatar("autre", null)))
        verify(dao).upsert(
            ProfilEntity(
                pseudo = "Léa", avatarSeed = "autre", avatarUrl = null,
                activeRoomCode = "K7P2Q", activePlayerId = "p1", activeToken = "tok",
            )
        )
    }

    @Test
    fun `lecture, ecriture et effacement de la session`() = runTest {
        val dao = mock<ProfilDao> { onBlocking { get() } doReturn stored }
        val repository = LocalProfilRepository(dao)
        assertEquals(Session("K7P2Q", "p1", "tok"), repository.activeSession())

        repository.saveSession(Session("ABCDE", "p9", "t9"))
        verify(dao).updateSession("ABCDE", "p9", "t9")

        repository.clearSession()
        verify(dao).updateSession(null, null, null)
    }

    @Test
    fun `session incomplete = pas de session`() = runTest {
        val dao = mock<ProfilDao> { onBlocking { get() } doReturn stored.copy(activeToken = null) }
        assertNull(LocalProfilRepository(dao).activeSession())
    }
}

class LocalPartieRepositoryTest {

    @Test
    fun `l'historique Room ignore les roles inconnus`() = runTest {
        val dao = mock<PartieDao> {
            on { observeAll() } doReturn flowOf(
                listOf(PartieEntity("g1", 10L, "SEER", true), PartieEntity("g2", 5L, "CUPIDON", false))
            )
        }
        val parties = LocalPartieRepository(dao).parties.first()
        assertEquals(listOf(Partie("g1", 10L, Role.SEER, true)), parties)
    }

    @Test
    fun `enregistrer une partie ecrit l'entite`() = runTest {
        val dao = mock<PartieDao>()
        LocalPartieRepository(dao).record(Partie("g1", 10L, Role.HUNTER, false))
        verify(dao).insert(PartieEntity("g1", 10L, "HUNTER", false))
    }
}
