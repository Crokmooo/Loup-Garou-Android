package fr.lynx.loupgarou.domain

import fr.lynx.loupgarou.domain.CompositionSuggester.CompositionError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompositionSuggesterTest {

    @Test
    fun `la composition proposee couvre exactement le nombre de joueurs`() {
        for (n in 6..16) {
            val composition = CompositionSuggester.suggest(n)
            assertEquals("total pour $n joueurs", n, composition.total)
            assertNull("composition valide pour $n joueurs", CompositionSuggester.validate(composition, n))
        }
    }

    @Test
    fun `nombre de loups et roles speciaux selon la taille`() {
        val six = CompositionSuggester.suggest(6)
        assertEquals(1, six.werewolves)
        assertTrue(six.seer)
        assertFalse(six.witch)
        assertFalse(six.hunter)

        val ten = CompositionSuggester.suggest(10)
        assertEquals(2, ten.werewolves)
        assertTrue(ten.witch)
        assertTrue(ten.hunter)

        assertEquals(4, CompositionSuggester.suggest(16).werewolves)
    }

    @Test
    fun `le nombre de joueurs est borne entre 6 et 16`() {
        assertEquals(6, CompositionSuggester.suggest(2).total)
        assertEquals(16, CompositionSuggester.suggest(40).total)
    }

    @Test
    fun `rebalance recalcule les villageois`() {
        val base = CompositionSuggester.suggest(8)
        val edited = CompositionSuggester.rebalance(base.copy(hunter = true, werewolves = 3), 8)
        assertEquals(8, edited.total)
        assertEquals(8 - 3 - 3, edited.villagers)
    }

    @Test
    fun `validate detecte les compositions impossibles`() {
        val base = CompositionSuggester.suggest(6)
        assertEquals(CompositionError.NO_WEREWOLF, CompositionSuggester.validate(base.copy(werewolves = 0, villagers = 5), 6))
        assertEquals(
            CompositionError.TOO_MANY_WEREWOLVES,
            CompositionSuggester.validate(CompositionSuggester.rebalance(base.copy(werewolves = 3), 6), 6),
        )
        assertEquals(CompositionError.TOO_MANY_ROLES, CompositionSuggester.validate(base.copy(villagers = -1), 6))
    }
}
