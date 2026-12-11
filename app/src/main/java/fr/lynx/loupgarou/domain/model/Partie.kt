package fr.lynx.loupgarou.domain.model

/** Une partie terminée, telle qu'enregistrée dans l'historique local. */
data class Partie(
    val gameId: String,
    val dateMillis: Long,
    val role: Role,
    val won: Boolean,
)

data class HistoriqueStats(
    val played: Int,
    val wins: Int,
)
