package fr.lynx.loupgarou.ui.rooms

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.lynx.loupgarou.domain.CompositionSuggester
import fr.lynx.loupgarou.ui.common.formatDuration
import fr.lynx.loupgarou.ui.common.summary
import fr.lynx.loupgarou.ui.components.ErrorText
import fr.lynx.loupgarou.ui.components.PrimaryButton
import fr.lynx.loupgarou.ui.components.SecondaryButton
import fr.lynx.loupgarou.ui.theme.LoupGarouTheme
import kotlin.math.roundToInt

@Composable
fun RoomsRoute(
    onEnterRoom: () -> Unit,
    onBack: () -> Unit,
    viewModel: RoomsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                RoomsEvent.EnterRoom -> onEnterRoom()
            }
        }
    }
    RoomsScreen(state = state, actions = viewModel, onBack = onBack)
}

@Composable
fun RoomsScreen(state: RoomsUiState, actions: RoomsActions, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onBack) { Text("← Accueil") }
            Spacer(Modifier.weight(1f))
        }
        Text("Parties", style = MaterialTheme.typography.headlineMedium)
        SecondaryTabRow(selectedTabIndex = state.tab.ordinal, modifier = Modifier.padding(vertical = 12.dp)) {
            Tab(selected = state.tab == RoomsTab.CREER, onClick = { actions.selectTab(RoomsTab.CREER) }, text = { Text("Créer") })
            Tab(selected = state.tab == RoomsTab.REJOINDRE, onClick = { actions.selectTab(RoomsTab.REJOINDRE) }, text = { Text("Rejoindre") })
        }

        if (state.resuming) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(Modifier.width(18.dp), strokeWidth = 2.dp)
                Text("Recherche d'une partie en cours…", style = MaterialTheme.typography.bodySmall)
            }
        }

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (state.tab) {
                RoomsTab.CREER -> CreateTab(state, actions)
                RoomsTab.REJOINDRE -> JoinTab(state, actions)
            }
            ErrorText(state.error)
            if (state.canRetry) SecondaryButton(text = "Réessayer", onClick = { actions.retry() })
        }
    }
}

@Composable
private fun CreateTab(state: RoomsUiState, actions: RoomsActions) {
    LabeledSlider(
        label = "Nombre de joueurs",
        valueText = "${state.playerCount}",
        value = state.playerCount,
        range = CompositionSuggester.MIN_PLAYERS..CompositionSuggester.MAX_PLAYERS,
        step = 1,
        onChange = { actions.onPlayerCountChange(it) },
    )

    Text("Composition des rôles", style = MaterialTheme.typography.titleMedium)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("🐺 Loups-garous", modifier = Modifier.weight(1f))
        FilledTonalIconButton(onClick = { actions.changeWerewolves(-1) }) { Text("−") }
        Text("${state.composition.werewolves}", modifier = Modifier.padding(horizontal = 12.dp), style = MaterialTheme.typography.titleMedium)
        FilledTonalIconButton(onClick = { actions.changeWerewolves(+1) }) { Text("+") }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = state.composition.seer, onClick = { actions.toggleSeer() }, label = { Text("🔮 Voyante") })
        FilterChip(selected = state.composition.witch, onClick = { actions.toggleWitch() }, label = { Text("🧪 Sorcière") })
        FilterChip(selected = state.composition.hunter, onClick = { actions.toggleHunter() }, label = { Text("🏹 Chasseur") })
    }
    Text(state.composition.summary(), style = MaterialTheme.typography.bodyMedium)
    if (!state.isSuggestedComposition) {
        TextButton(onClick = { actions.resetComposition() }) { Text("Revenir à la composition proposée") }
    }
    ErrorText(state.compositionError)

    Text("Durée des phases", style = MaterialTheme.typography.titleMedium)
    LabeledSlider("Chaque rôle la nuit", formatDuration(state.nightSeconds.toLong()), state.nightSeconds, 15..60, 5) {
        actions.onNightSecondsChange(it)
    }
    LabeledSlider("Débat", formatDuration(state.debateSeconds.toLong()), state.debateSeconds, 30..300, 30) {
        actions.onDebateSecondsChange(it)
    }
    LabeledSlider("Vote", formatDuration(state.voteSeconds.toLong()), state.voteSeconds, 15..120, 15) {
        actions.onVoteSecondsChange(it)
    }

    PrimaryButton(text = "Créer la room", onClick = { actions.create() }, enabled = state.canCreate, loading = state.loading)
}

@Composable
private fun JoinTab(state: RoomsUiState, actions: RoomsActions) {
    Text(
        "Entre le code de la partie",
        style = MaterialTheme.typography.bodyMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = state.code,
        onValueChange = { actions.onCodeChange(it) },
        placeholder = { Text("K7P2Q") },
        singleLine = true,
        textStyle = TextStyle(fontSize = 28.sp, letterSpacing = 8.sp, textAlign = TextAlign.Center),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { actions.join() }),
        modifier = Modifier.fillMaxWidth(),
    )
    PrimaryButton(text = "Rejoindre", onClick = { actions.join() }, enabled = state.canJoin, loading = state.loading)
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Int,
    range: IntRange,
    step: Int,
    onChange: (Int) -> Unit,
) {
    Column {
        Row {
            Text(label, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.labelLarge)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(((it / step).roundToInt() * step).coerceIn(range.first, range.last)) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first) / step - 1,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun RoomsScreenPreview() {
    LoupGarouTheme { RoomsScreen(state = RoomsUiState(resuming = false), actions = object : RoomsActions {}, onBack = {}) }
}
