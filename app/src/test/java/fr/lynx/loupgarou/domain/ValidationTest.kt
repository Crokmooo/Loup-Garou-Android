package fr.lynx.loupgarou.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidationTest {

    @Test
    fun `pseudo entre 3 et 16 caracteres apres trim`() {
        assertNull(Validation.validatePseudo("Max"))
        assertNull(Validation.validatePseudo("  Léa  "))
        assertNull(Validation.validatePseudo("a".repeat(16)))
        assertEquals(Validation.PseudoError.TOO_SHORT, Validation.validatePseudo("  ab "))
        assertEquals(Validation.PseudoError.TOO_SHORT, Validation.validatePseudo(""))
        assertEquals(Validation.PseudoError.TOO_LONG, Validation.validatePseudo("a".repeat(17)))
    }

    @Test
    fun `le code de room est normalise en majuscules sans caracteres ambigus`() {
        assertEquals("K7P2Q", Validation.normalizeRoomCode("k7p2q"))
        assertEquals("K7P2Q", Validation.normalizeRoomCode(" k-7 p2q!!"))
        assertEquals("ABCDE", Validation.normalizeRoomCode("abcdefgh"))
        // O, 0, I et 1 n'existent pas dans les codes (trop faciles à confondre)
        assertEquals("", Validation.normalizeRoomCode("O0I1"))
    }

    @Test
    fun `un message de chat tient sur une ligne et ne depasse pas la limite`() {
        assertEquals("C'est lui le loup", Validation.normalizeChatMessage("  C'est   lui\nle loup "))
        assertNull(Validation.normalizeChatMessage("   "))
        assertEquals(200, Validation.normalizeChatMessage("a".repeat(200))?.length)
        assertNull(Validation.normalizeChatMessage("a".repeat(201)))
    }

    @Test
    fun `un code valide fait exactement 5 caracteres autorises`() {
        assertTrue(Validation.isValidRoomCode("K7P2Q"))
        assertFalse(Validation.isValidRoomCode("K7P2"))
        assertFalse(Validation.isValidRoomCode("K7P2O"))
        assertFalse(Validation.isValidRoomCode("k7p2q"))
    }
}
