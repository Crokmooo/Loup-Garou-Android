package fr.lynx.loupgarou.ui

import fr.lynx.loupgarou.domain.CompositionSuggester
import fr.lynx.loupgarou.domain.Validation
import fr.lynx.loupgarou.domain.model.DeathCause
import fr.lynx.loupgarou.domain.model.GameError
import fr.lynx.loupgarou.domain.model.GameException
import fr.lynx.loupgarou.domain.model.Role
import fr.lynx.loupgarou.ui.accueil.toMessage
import fr.lynx.loupgarou.ui.common.description
import fr.lynx.loupgarou.ui.common.emoji
import fr.lynx.loupgarou.ui.common.formatDuration
import fr.lynx.loupgarou.ui.common.isRetryable
import fr.lynx.loupgarou.ui.common.label
import fr.lynx.loupgarou.ui.common.summary
import fr.lynx.loupgarou.ui.common.toMessage
import fr.lynx.loupgarou.ui.rooms.toMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommonTextsTest {

    @Test
    fun `chaque erreur a un message clair`() {
        GameError.entries.forEach { assertTrue(it.toMessage().isNotBlank()) }
        assertEquals("Cette room est pleine.", GameException(GameError.ROOM_FULL).toMessage())
        assertEquals("Une erreur inattendue est survenue.", IllegalStateException().toMessage())
        assertTrue(GameException(GameError.NETWORK).isRetryable)
        assertFalse(GameException(GameError.ROOM_FULL).isRetryable)
        Validation.PseudoError.entries.forEach { assertTrue(it.toMessage().isNotBlank()) }
        CompositionSuggester.CompositionError.entries.forEach { assertTrue(it.toMessage().isNotBlank()) }
    }

    @Test
    fun `textes des roles et des morts`() {
        Role.entries.forEach {
            assertTrue(it.label.isNotBlank())
            assertTrue(it.emoji.isNotBlank())
            assertTrue(it.description.isNotBlank())
        }
        DeathCause.entries.forEach { assertTrue(it.label.isNotBlank()) }
    }

    @Test
    fun `resume de composition et durees`() {
        assertEquals("2 loups · Voyante · Sorcière · Chasseur · 5 villageois", CompositionSuggester.suggest(10).summary())
        assertEquals("1 loup · Voyante · 4 villageois", CompositionSuggester.suggest(6).summary())
        assertEquals("2:05", formatDuration(125))
        assertEquals("0:00", formatDuration(-3))
    }
}
