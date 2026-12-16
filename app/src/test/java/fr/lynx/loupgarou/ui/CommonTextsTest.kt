package fr.lynx.loupgarou.ui

import fr.lynx.loupgarou.domain.CompositionSuggester
import fr.lynx.loupgarou.domain.Validation
import fr.lynx.loupgarou.domain.model.Camp
import fr.lynx.loupgarou.domain.model.DeathCause
import fr.lynx.loupgarou.domain.model.GameError
import fr.lynx.loupgarou.domain.model.GameException
import fr.lynx.loupgarou.domain.model.Role
import fr.lynx.loupgarou.ui.accueil.toMessage
import fr.lynx.loupgarou.ui.common.descriptionRes
import fr.lynx.loupgarou.ui.common.emoji
import fr.lynx.loupgarou.ui.common.formatDuration
import fr.lynx.loupgarou.ui.common.isRetryable
import fr.lynx.loupgarou.ui.common.label
import fr.lynx.loupgarou.ui.common.labelRes
import fr.lynx.loupgarou.ui.common.summary
import fr.lynx.loupgarou.ui.common.text
import fr.lynx.loupgarou.ui.common.toMessage
import fr.lynx.loupgarou.ui.common.withArticleRes
import fr.lynx.loupgarou.ui.rooms.toMessage
import fr.lynx.loupgarou.util.text
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommonTextsTest {

    @Test
    fun `chaque erreur a un message clair`() {
        GameError.entries.forEach { assertTrue(it.toMessage().text().isNotBlank()) }
        assertEquals("Cette room est pleine.", GameException(GameError.ROOM_FULL).toMessage().text())
        assertEquals("Une erreur inattendue est survenue.", IllegalStateException().toMessage().text())
        assertEquals("Ton pseudo doit faire entre 3 et 16 caractères.", GameError.INVALID_NAME.toMessage().text())
        assertTrue(GameException(GameError.NETWORK).isRetryable)
        assertFalse(GameException(GameError.ROOM_FULL).isRetryable)
        Validation.PseudoError.entries.forEach { assertTrue(it.toMessage().text().isNotBlank()) }
        CompositionSuggester.CompositionError.entries.forEach { assertTrue(it.toMessage().text().isNotBlank()) }
    }

    @Test
    fun `textes des roles et des morts`() {
        Role.entries.forEach {
            assertTrue(it.label.text().isNotBlank())
            assertTrue(it.emoji.isNotBlank())
            assertTrue(text(it.descriptionRes).text().isNotBlank())
            assertTrue(text(it.withArticleRes).text().isNotBlank())
        }
        DeathCause.entries.forEach { assertTrue(text(it.labelRes).text().isNotBlank()) }
        Camp.entries.forEach { assertTrue(text(it.labelRes).text().isNotBlank()) }
        assertEquals("Sorcière", Role.WITCH.label.text())
    }

    @Test
    fun `resume de composition et durees`() {
        assertEquals("2 loups · Voyante · Sorcière · Chasseur · 5 villageois", CompositionSuggester.suggest(10).summary().text())
        assertEquals("1 loup · Voyante · 4 villageois", CompositionSuggester.suggest(6).summary().text())
        assertEquals("2:05", formatDuration(125))
        assertEquals("0:00", formatDuration(-3))
    }
}
