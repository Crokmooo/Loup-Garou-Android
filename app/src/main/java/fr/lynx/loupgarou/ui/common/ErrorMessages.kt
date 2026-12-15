package fr.lynx.loupgarou.ui.common

import fr.lynx.loupgarou.domain.model.GameError
import fr.lynx.loupgarou.domain.model.GameException

fun GameError.toMessage(): String = when (this) {
    GameError.ROOM_NOT_FOUND -> "Code invalide : aucune room ne correspond."
    GameError.ROOM_FULL -> "Cette room est pleine."
    GameError.GAME_ALREADY_STARTED -> "La partie a déjà commencé."
    GameError.NAME_TAKEN -> "Ce pseudo est déjà pris dans cette room."
    GameError.INVALID_NAME -> "Ton pseudo doit faire entre 3 et 16 caractères."
    GameError.NOT_HOST -> "Seul l'hôte peut faire ça."
    GameError.NOT_ENOUGH_PLAYERS -> "Pas assez de joueurs pour lancer la partie."
    GameError.PLAYERS_NOT_READY -> "Tous les joueurs ne sont pas prêts."
    GameError.ACTION_NOT_ALLOWED -> "Ce n'est pas ton tour."
    GameError.CHAT_CLOSED -> "Le chat n'est ouvert que pendant le débat."
    GameError.INVALID_MESSAGE -> "Ton message est vide ou trop long."
    GameError.UNAUTHORIZED -> "Ta place dans la room a expiré."
    GameError.NETWORK -> "Pas de réseau ou serveur injoignable."
    GameError.TIMEOUT -> "Le serveur met trop de temps à répondre."
    GameError.SERVER -> "Le serveur a rencontré un problème."
    GameError.UNKNOWN -> "Une erreur inattendue est survenue."
}

fun Throwable.toMessage(): String = ((this as? GameException)?.error ?: GameError.UNKNOWN).toMessage()

/** Les erreurs qui méritent un bouton « Réessayer ». */
val Throwable.isRetryable: Boolean
    get() = (this as? GameException)?.error in setOf(GameError.NETWORK, GameError.TIMEOUT, GameError.SERVER)
