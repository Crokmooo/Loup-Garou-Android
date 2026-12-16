package fr.lynx.loupgarou.ui.accueil

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import fr.lynx.loupgarou.R
import fr.lynx.loupgarou.domain.Validation
import fr.lynx.loupgarou.domain.model.Avatar
import fr.lynx.loupgarou.domain.usecase.ObserveProfilUseCase
import fr.lynx.loupgarou.domain.usecase.SaveProfilUseCase
import fr.lynx.loupgarou.domain.usecase.SuggestAvatarsUseCase
import fr.lynx.loupgarou.ui.common.UiText
import fr.lynx.loupgarou.ui.common.text
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AccueilUiState(
    val pseudo: String = "",
    val pseudoError: UiText? = null,
    val avatars: List<Avatar> = emptyList(),
    val selectedSeed: String? = null,
    val loadingAvatars: Boolean = false,
    val avatarsOffline: Boolean = false,
    val saving: Boolean = false,
) {
    val canPlay: Boolean
        get() = Validation.validatePseudo(pseudo) == null && selectedSeed != null && !saving
}

sealed interface AccueilEvent {
    data object OpenRooms : AccueilEvent
}

@HiltViewModel
class AccueilViewModel @Inject constructor(
    private val observeProfilUseCase: ObserveProfilUseCase,
    private val saveProfilUseCase: SaveProfilUseCase,
    private val suggestAvatarsUseCase: SuggestAvatarsUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(AccueilUiState())
    val state: StateFlow<AccueilUiState> = _state.asStateFlow()

    private val _events = Channel<AccueilEvent>(Channel.BUFFERED)
    val events: Flow<AccueilEvent> = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            // Profil enregistré dans Room : disponible même hors ligne.
            observeProfilUseCase().first()?.let { saved ->
                _state.update {
                    it.copy(pseudo = saved.pseudo, selectedSeed = saved.avatar.seed, avatars = listOf(saved.avatar))
                }
            }
            loadAvatars()
        }
    }

    fun loadAvatars() {
        viewModelScope.launch {
            _state.update { it.copy(loadingAvatars = true) }
            val suggested = suggestAvatarsUseCase()
            _state.update { current ->
                val kept = current.avatars.firstOrNull { it.seed == current.selectedSeed }
                val avatars = (listOfNotNull(kept) + suggested).distinctBy { it.seed }
                current.copy(
                    avatars = avatars,
                    selectedSeed = current.selectedSeed ?: avatars.firstOrNull()?.seed,
                    loadingAvatars = false,
                    avatarsOffline = suggested.all { it.url == null },
                )
            }
        }
    }

    fun onPseudoChange(value: String) {
        val pseudo = value.take(Validation.PSEUDO_MAX)
        _state.update { it.copy(pseudo = pseudo, pseudoError = null) }
    }

    fun onSelectAvatar(seed: String) {
        _state.update { it.copy(selectedSeed = seed) }
    }

    fun play() {
        val current = _state.value
        val avatar = current.avatars.firstOrNull { it.seed == current.selectedSeed } ?: return
        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            val error = saveProfilUseCase(current.pseudo, avatar)
            _state.update { it.copy(saving = false, pseudoError = error?.toMessage()) }
            if (error == null) _events.send(AccueilEvent.OpenRooms)
        }
    }
}

fun Validation.PseudoError.toMessage(): UiText = when (this) {
    Validation.PseudoError.TOO_SHORT -> text(R.string.pseudo_error_too_short, Validation.PSEUDO_MIN)
    Validation.PseudoError.TOO_LONG -> text(R.string.pseudo_error_too_long, Validation.PSEUDO_MAX)
}
