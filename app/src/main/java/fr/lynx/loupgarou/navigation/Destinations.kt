package fr.lynx.loupgarou.navigation

import fr.lynx.loupgarou.domain.model.GameScreen

object Destinations {
    const val ACCUEIL = "accueil"
    const val ROOMS = "rooms"
    const val LOBBY = "lobby"
    const val NUIT = "nuit"
    const val JOUR = "jour"
    const val FIN = "fin"
    const val HISTORIQUE = "historique"

    /** Écrans dont l'affichage est piloté par l'état reçu du serveur. */
    val GAME_ROUTES = setOf(LOBBY, NUIT, JOUR, FIN)
}

val GameScreen.route: String
    get() = when (this) {
        GameScreen.LOBBY -> Destinations.LOBBY
        GameScreen.NUIT -> Destinations.NUIT
        GameScreen.JOUR -> Destinations.JOUR
        GameScreen.FIN -> Destinations.FIN
    }
