package fr.lynx.loupgarou.ui.common

import fr.lynx.loupgarou.domain.model.Camp
import fr.lynx.loupgarou.domain.model.DeathCause
import fr.lynx.loupgarou.domain.model.Role
import fr.lynx.loupgarou.domain.model.RoleComposition

/** Textes affichés pour les rôles et les événements (l'app est en français). */
val Role.label: String
    get() = when (this) {
        Role.VILLAGER -> "Villageois"
        Role.WEREWOLF -> "Loup-Garou"
        Role.SEER -> "Voyante"
        Role.WITCH -> "Sorcière"
        Role.HUNTER -> "Chasseur"
    }

val Role.withArticle: String
    get() = when (this) {
        Role.VILLAGER -> "un villageois"
        Role.WEREWOLF -> "un loup-garou"
        Role.SEER -> "la voyante"
        Role.WITCH -> "la sorcière"
        Role.HUNTER -> "le chasseur"
    }

val Role.emoji: String
    get() = when (this) {
        Role.VILLAGER -> "🧑‍🌾"
        Role.WEREWOLF -> "🐺"
        Role.SEER -> "🔮"
        Role.WITCH -> "🧪"
        Role.HUNTER -> "🏹"
    }

val Role.description: String
    get() = when (this) {
        Role.VILLAGER -> "Démasque les loups pendant le débat et vote juste."
        Role.WEREWOLF -> "Chaque nuit, dévore un villageois avec ta meute. Le jour, fais-toi discret."
        Role.SEER -> "Chaque nuit, découvre le vrai rôle d'un joueur."
        Role.WITCH -> "Une potion de vie, une potion de mort : une seule fois chacune."
        Role.HUNTER -> "Si tu meurs, tu emportes un joueur de ton choix avec toi."
    }

val Camp.label: String
    get() = when (this) {
        Camp.VILLAGE -> "Les villageois ont gagné"
        Camp.WOLVES -> "Les loups-garous ont gagné"
    }

val DeathCause.label: String
    get() = when (this) {
        DeathCause.DEVOURED -> "a été dévoré par les loups-garous"
        DeathCause.POISONED -> "a été empoisonné par la sorcière"
        DeathCause.VOTED -> "a été éliminé par le village"
        DeathCause.SHOT -> "a été abattu par le chasseur"
        DeathCause.LEFT -> "a quitté la partie"
    }

/** « 2 loups · Voyante · Sorcière · 4 villageois » */
fun RoleComposition.summary(): String = buildList {
    add(if (werewolves > 1) "$werewolves loups" else "1 loup")
    if (seer) add("Voyante")
    if (witch) add("Sorcière")
    if (hunter) add("Chasseur")
    if (villagers > 0) add(if (villagers > 1) "$villagers villageois" else "1 villageois")
}.joinToString(" · ")

/** 125 -> « 2:05 » */
fun formatDuration(totalSeconds: Long): String {
    val seconds = totalSeconds.coerceAtLeast(0)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
