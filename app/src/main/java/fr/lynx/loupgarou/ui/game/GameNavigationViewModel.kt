package fr.lynx.loupgarou.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import fr.lynx.loupgarou.domain.model.GameEvent
import fr.lynx.loupgarou.domain.model.GameScreen
import fr.lynx.loupgarou.domain.usecase.ObserveGameEventsUseCase
import fr.lynx.loupgarou.domain.usecase.ObserveGameStateUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * Le serveur décide de la phase : ce ViewModel traduit l'état reçu en écran à afficher
 * (lobby, nuit, jour, fin) pour que la navigation suive le maître du jeu.
 */
@HiltViewModel
class GameNavigationViewModel @Inject constructor(
    observeGameStateUseCase: ObserveGameStateUseCase,
    observeGameEventsUseCase: ObserveGameEventsUseCase,
) : ViewModel() {

    val screen: StateFlow<GameScreen?> = observeGameStateUseCase()
        .map { it?.screen }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val events: Flow<GameEvent> = observeGameEventsUseCase()
}
