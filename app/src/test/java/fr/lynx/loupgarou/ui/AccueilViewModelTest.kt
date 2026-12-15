package fr.lynx.loupgarou.ui

import fr.lynx.loupgarou.data.AvatarRepository
import fr.lynx.loupgarou.data.ProfilRepository
import fr.lynx.loupgarou.domain.model.Avatar
import fr.lynx.loupgarou.domain.model.Profil
import fr.lynx.loupgarou.domain.usecase.ObserveProfilUseCase
import fr.lynx.loupgarou.domain.usecase.SaveProfilUseCase
import fr.lynx.loupgarou.domain.usecase.SuggestAvatarsUseCase
import fr.lynx.loupgarou.ui.accueil.AccueilEvent
import fr.lynx.loupgarou.ui.accueil.AccueilViewModel
import fr.lynx.loupgarou.util.MainDispatcherRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify

class AccueilViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val online = listOf(Avatar("a", "https://a"), Avatar("b", "https://b"))

    private fun viewModel(saved: Profil?, avatars: List<Avatar> = online, profils: ProfilRepository = mock { on { profil } doReturn flowOf(saved) }): AccueilViewModel {
        val avatarRepository = mock<AvatarRepository> { onBlocking { suggestAvatars(any()) } doReturn avatars }
        return AccueilViewModel(ObserveProfilUseCase(profils), SaveProfilUseCase(profils), SuggestAvatarsUseCase(avatarRepository))
    }

    @Test
    fun `premier lancement - avatars proposes et premier selectionne`() {
        val state = viewModel(saved = null).state.value
        assertEquals(online, state.avatars)
        assertEquals("a", state.selectedSeed)
        assertFalse(state.canPlay) // pas encore de pseudo
        assertFalse(state.avatarsOffline)
    }

    @Test
    fun `le profil enregistre est pre-rempli et son avatar conserve`() {
        val saved = Profil("Max", Avatar("mine", "https://mine"))
        val state = viewModel(saved).state.value
        assertEquals("Max", state.pseudo)
        assertEquals("mine", state.selectedSeed)
        assertEquals(listOf("mine", "a", "b"), state.avatars.map { it.seed })
        assertTrue(state.canPlay)
    }

    @Test
    fun `hors ligne - avatars par defaut signales`() {
        val state = viewModel(saved = null, avatars = listOf(Avatar("x", null))).state.value
        assertTrue(state.avatarsOffline)
    }

    @Test
    fun `pseudo invalide - message d'erreur et pas de navigation`() = runTest {
        val profils = mock<ProfilRepository> { on { profil } doReturn flowOf(null) }
        val vm = viewModel(saved = null, profils = profils)
        vm.onPseudoChange("ab")
        vm.play()
        assertNotNull(vm.state.value.pseudoError)
        verify(profils, never()).saveProfil(any())
    }

    @Test
    fun `jouer enregistre le profil puis ouvre les rooms`() = runTest {
        val profils = mock<ProfilRepository> { on { profil } doReturn flowOf(null) }
        val vm = viewModel(saved = null, profils = profils)
        vm.onPseudoChange("Léa la louve qui a un nom trop long")
        assertEquals(16, vm.state.value.pseudo.length)
        vm.onPseudoChange("Léa")
        vm.onSelectAvatar("b")
        vm.play()
        assertEquals(AccueilEvent.OpenRooms, vm.events.first())
        verify(profils).saveProfil(Profil("Léa", Avatar("b", "https://b")))
    }
}
