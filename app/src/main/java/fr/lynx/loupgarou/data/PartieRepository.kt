package fr.lynx.loupgarou.data

import fr.lynx.loupgarou.domain.model.Partie
import kotlinx.coroutines.flow.Flow

interface PartieRepository {
    /** Historique, de la plus récente à la plus ancienne. Disponible hors ligne. */
    val parties: Flow<List<Partie>>

    /** Enregistre une partie terminée ; sans effet si elle est déjà connue. */
    suspend fun record(partie: Partie)
}
