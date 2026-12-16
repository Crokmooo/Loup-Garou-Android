package fr.lynx.loupgarou.ui.historique

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import fr.lynx.loupgarou.R
import fr.lynx.loupgarou.domain.model.Partie
import fr.lynx.loupgarou.domain.usecase.ObserveHistoriqueUseCase
import fr.lynx.loupgarou.domain.usecase.stats
import fr.lynx.loupgarou.ui.common.UiText
import fr.lynx.loupgarou.ui.common.label
import fr.lynx.loupgarou.ui.common.text
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class PartieUi(val id: String, val text: UiText, val won: Boolean)

data class HistoriqueUiState(
    val loading: Boolean = true,
    val played: Int = 0,
    val wins: Int = 0,
    val items: List<PartieUi> = emptyList(),
)

private val DateFormat = DateTimeFormatter.ofPattern("dd/MM")

/** « 12/11 · Loup-Garou · Victoire » */
fun List<Partie>.toHistoriqueUiState(zone: ZoneId = ZoneId.systemDefault()): HistoriqueUiState {
    val stats = stats()
    return HistoriqueUiState(
        loading = false,
        played = stats.played,
        wins = stats.wins,
        items = map { partie ->
            val date = Instant.ofEpochMilli(partie.dateMillis).atZone(zone).format(DateFormat)
            PartieUi(
                id = partie.gameId,
                text = text(
                    R.string.historique_item,
                    date,
                    partie.role.label,
                    text(if (partie.won) R.string.historique_win else R.string.historique_loss),
                ),
                won = partie.won,
            )
        },
    )
}

@HiltViewModel
class HistoriqueViewModel @Inject constructor(
    observeHistoriqueUseCase: ObserveHistoriqueUseCase,
) : ViewModel() {
    // Flow depuis Room : fonctionne hors ligne et se met à jour tout seul.
    val state: StateFlow<HistoriqueUiState> = observeHistoriqueUseCase()
        .map { it.toHistoriqueUiState() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoriqueUiState())
}
