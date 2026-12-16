package fr.lynx.loupgarou.util

import fr.lynx.loupgarou.R
import fr.lynx.loupgarou.ui.common.UiText
import org.w3c.dom.Element
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Traduit un [UiText] en texte français pour les tests unitaires, sans émulateur :
 * on relit directement res/values/strings.xml, comme le ferait Android.
 * Les tests vérifient ainsi le vrai texte affiché, pas seulement un identifiant.
 */
fun UiText.text(): String = when (this) {
    is UiText.Raw -> value
    is UiText.Res -> TestStrings.format(TestStrings.string(id), args)
    is UiText.Plural -> TestStrings.format(TestStrings.plural(id, count), listOf(count))
    is UiText.Joined -> parts.joinToString(separator) { it.text() }
}

/** Pratique pour les états d'écran où le texte est facultatif. */
fun UiText?.textOrNull(): String? = this?.text()

private object TestStrings {
    private val file = listOf("src/main/res/values/strings.xml", "app/src/main/res/values/strings.xml")
        .map(::File).first { it.exists() }

    private val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).documentElement

    private val strings: Map<String, String> = document.getElementsByTagName("string").let { nodes ->
        (0 until nodes.length).associate { i ->
            val e = nodes.item(i) as Element
            e.getAttribute("name") to unescape(e.textContent)
        }
    }

    private val plurals: Map<String, Map<String, String>> = document.getElementsByTagName("plurals").let { nodes ->
        (0 until nodes.length).associate { i ->
            val e = nodes.item(i) as Element
            val items = e.getElementsByTagName("item")
            e.getAttribute("name") to (0 until items.length).associate { j ->
                val item = items.item(j) as Element
                item.getAttribute("quantity") to unescape(item.textContent)
            }
        }
    }

    private val stringNames = R.string::class.java.fields.associate { it.getInt(null) to it.name }
    private val pluralNames = R.plurals::class.java.fields.associate { it.getInt(null) to it.name }

    fun string(id: Int): String = strings.getValue(stringNames.getValue(id))

    /** Règle du français : « one » pour 0 et 1, « other » au-delà. */
    fun plural(id: Int, count: Int): String {
        val forms = plurals.getValue(pluralNames.getValue(id))
        return forms.getValue(if (count <= 1) "one" else "other")
    }

    fun format(pattern: String, args: List<Any>): String =
        if (args.isEmpty()) pattern
        else String.format(Locale.FRENCH, pattern, *args.map { if (it is UiText) it.text() else it }.toTypedArray())

    /** Mêmes règles qu'Android : guillemets qui gardent les espaces, sinon espaces réduits, puis échappements. */
    private fun unescape(raw: String): String {
        val quoted = raw.length >= 2 && raw.startsWith("\"") && raw.endsWith("\"")
        val text = if (quoted) raw.substring(1, raw.length - 1) else raw.trim().replace(Regex("\\s+"), " ")
        return text
            .replace("\\'", "'")
            .replace("\\\"", "\"")
            .replace("\\?", "?")
            .replace("\\@", "@")
            .replace("\\n", "\n")
    }
}
