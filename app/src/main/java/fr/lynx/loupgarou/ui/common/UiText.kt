package fr.lynx.loupgarou.ui.common

import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalResources

/**
 * Texte à afficher, décrit sans Android : un identifiant de `strings.xml` et ses arguments.
 *
 * Les ViewModels construisent des [UiText] au lieu de phrases : leurs fonctions de transformation
 * restent pures et testables sans `Context`. L'écran les traduit en `String` avec [asString].
 */
sealed interface UiText {
    /** Une chaîne de `strings.xml`. Un argument peut lui-même être un [UiText]. */
    data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText

    /** Une chaîne au pluriel (`<plurals>`) : [count] choisit la forme, puis sert d'argument. */
    data class Plural(@PluralsRes val id: Int, val count: Int) : UiText

    /** Un texte qui ne vient pas de l'app : nom d'un joueur, narration envoyée par le serveur. */
    data class Raw(val value: String) : UiText

    /** Plusieurs textes mis bout à bout, par exemple « 2 loups · Voyante · 4 villageois ». */
    data class Joined(val parts: List<UiText>, val separator: String = " · ") : UiText
}

fun text(@StringRes id: Int, vararg args: Any): UiText = UiText.Res(id, args.toList())

fun plural(@PluralsRes id: Int, count: Int): UiText = UiText.Plural(id, count)

fun UiText.resolve(resources: Resources): String = when (this) {
    is UiText.Raw -> value
    is UiText.Res ->
        if (args.isEmpty()) resources.getString(id)
        else resources.getString(id, *args.map { if (it is UiText) it.resolve(resources) else it }.toTypedArray())
    is UiText.Plural -> resources.getQuantityString(id, count, count)
    is UiText.Joined -> parts.joinToString(separator) { it.resolve(resources) }
}

/** Version Compose : relue si la langue ou la configuration du téléphone change. */
@Composable
@ReadOnlyComposable
fun UiText.asString(): String = resolve(LocalResources.current)
