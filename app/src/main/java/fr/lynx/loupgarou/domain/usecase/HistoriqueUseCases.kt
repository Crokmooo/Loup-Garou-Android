package fr.lynx.loupgarou.domain.usecase

import fr.lynx.loupgarou.data.PartieRepository
import fr.lynx.loupgarou.domain.model.HistoriqueStats
import fr.lynx.loupgarou.domain.model.Partie
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

// Usecase OBSERVE HISTORIQUE (Room, hors ligne)
class ObserveHistoriqueUseCase @Inject constructor(private val repository: PartieRepository) {
    operator fun invoke(): Flow<List<Partie>> = repository.parties
}

fun List<Partie>.stats(): HistoriqueStats = HistoriqueStats(played = size, wins = count { it.won })
