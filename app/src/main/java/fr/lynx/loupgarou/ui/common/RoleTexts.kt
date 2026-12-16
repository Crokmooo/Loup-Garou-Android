package fr.lynx.loupgarou.ui.common

import androidx.annotation.StringRes
import fr.lynx.loupgarou.R
import fr.lynx.loupgarou.domain.model.Camp
import fr.lynx.loupgarou.domain.model.DeathCause
import fr.lynx.loupgarou.domain.model.Role
import fr.lynx.loupgarou.domain.model.RoleComposition

/** Textes des rôles et des événements : des identifiants de ressources, les phrases sont dans strings.xml. */
@get:StringRes
val Role.labelRes: Int
    get() = when (this) {
        Role.VILLAGER -> R.string.role_villager
        Role.WEREWOLF -> R.string.role_werewolf
        Role.SEER -> R.string.role_seer
        Role.WITCH -> R.string.role_witch
        Role.HUNTER -> R.string.role_hunter
    }

@get:StringRes
val Role.withArticleRes: Int
    get() = when (this) {
        Role.VILLAGER -> R.string.role_villager_article
        Role.WEREWOLF -> R.string.role_werewolf_article
        Role.SEER -> R.string.role_seer_article
        Role.WITCH -> R.string.role_witch_article
        Role.HUNTER -> R.string.role_hunter_article
    }

@get:StringRes
val Role.descriptionRes: Int
    get() = when (this) {
        Role.VILLAGER -> R.string.role_villager_description
        Role.WEREWOLF -> R.string.role_werewolf_description
        Role.SEER -> R.string.role_seer_description
        Role.WITCH -> R.string.role_witch_description
        Role.HUNTER -> R.string.role_hunter_description
    }

/** Les emojis sont des symboles, pas du texte à traduire : ils restent dans le code. */
val Role.emoji: String
    get() = when (this) {
        Role.VILLAGER -> "🧑‍🌾"
        Role.WEREWOLF -> "🐺"
        Role.SEER -> "🔮"
        Role.WITCH -> "🧪"
        Role.HUNTER -> "🏹"
    }

val Role.label: UiText get() = text(labelRes)

@get:StringRes
val Camp.labelRes: Int
    get() = when (this) {
        Camp.VILLAGE -> R.string.camp_village_won
        Camp.WOLVES -> R.string.camp_wolves_won
    }

@get:StringRes
val DeathCause.labelRes: Int
    get() = when (this) {
        DeathCause.DEVOURED -> R.string.death_devoured
        DeathCause.POISONED -> R.string.death_poisoned
        DeathCause.VOTED -> R.string.death_voted
        DeathCause.SHOT -> R.string.death_shot
        DeathCause.LEFT -> R.string.death_left
    }

/** « 2 loups · Voyante · Sorcière · 4 villageois » */
fun RoleComposition.summary(): UiText = UiText.Joined(
    buildList {
        add(plural(R.plurals.composition_werewolves, werewolves))
        if (seer) add(text(R.string.role_seer))
        if (witch) add(text(R.string.role_witch))
        if (hunter) add(text(R.string.role_hunter))
        if (villagers > 0) add(plural(R.plurals.composition_villagers, villagers))
    },
)

/** 125 -> « 2:05 » (un format de nombres, pas un texte à traduire). */
fun formatDuration(totalSeconds: Long): String {
    val seconds = totalSeconds.coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
