package fr.lynx.loupgarou.ui.nuit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.lynx.loupgarou.R
import fr.lynx.loupgarou.domain.model.Role
import fr.lynx.loupgarou.ui.common.asString
import fr.lynx.loupgarou.ui.common.text
import fr.lynx.loupgarou.ui.components.ConfirmDialog
import fr.lynx.loupgarou.ui.components.NarrationBanner
import fr.lynx.loupgarou.ui.components.PhaseTimer
import fr.lynx.loupgarou.ui.components.PlayerCell
import fr.lynx.loupgarou.ui.components.PlayerGrid
import fr.lynx.loupgarou.ui.components.PrimaryButton
import fr.lynx.loupgarou.ui.components.RoleCard
import fr.lynx.loupgarou.ui.components.SecondaryButton
import fr.lynx.loupgarou.ui.theme.NightTheme

@Composable
fun NuitRoute(onLeft: () -> Unit, viewModel: NuitViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                NuitEvent.Left -> onLeft()
            }
        }
    }
    NuitScreen(state = state, actions = viewModel)
}

/** Écran de nuit : toujours sombre, contenu selon le rôle et l'étape en cours. */
@Composable
fun NuitScreen(state: NuitUiState, actions: NuitActions) {
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    BackHandler { confirmLeave = true }

    NightTheme {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth()) {
                TextButton(onClick = { confirmLeave = true }) { Text(stringResource(R.string.common_quit)) }
                Spacer(Modifier.weight(1f))
            }
            if (state.loading) {
                CircularProgressIndicator()
                return@Column
            }
            Text(stringResource(R.string.nuit_title, state.day), style = MaterialTheme.typography.headlineMedium)
            PhaseTimer(deadline = state.deadline, durationMs = state.durationMs)
            NarrationBanner(state.narration)

            when (state.mode) {
                NightMode.INTRO, NightMode.SLEEPING, NightMode.DEAD -> SleepingContent(state)
                NightMode.WOLVES, NightMode.SEER, NightMode.WITCH -> ActionContent(state, actions, Modifier.weight(1f))
            }
        }
    }

    if (confirmLeave) {
        ConfirmDialog(
            title = stringResource(R.string.leave_game_title),
            text = stringResource(R.string.leave_game_text),
            confirmLabel = stringResource(R.string.common_quit),
            onConfirm = { confirmLeave = false; actions.leave() },
            onDismiss = { confirmLeave = false },
        )
    }
}

@Composable
private fun SleepingContent(state: NuitUiState) {
    Spacer(Modifier.padding(4.dp))
    RoleCard(role = state.role, teammates = state.teammates)
    Text(if (state.mode == NightMode.DEAD) "💀" else "🌙", fontSize = 48.sp)
    state.info?.let {
        Text(it.asString(), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ActionContent(state: NuitUiState, actions: NuitActions, modifier: Modifier) {
    state.info?.let {
        Text(it.asString(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
    state.witch?.let { witch ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (witch.canSave) {
                FilterChip(selected = witch.save, onClick = actions::toggleSave, label = { Text(stringResource(R.string.nuit_witch_save)) })
            }
        }
        if (witch.canPoison) {
            Text(
                stringResource(R.string.nuit_witch_poison_hint),
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
            )
        }
    }
    PlayerGrid(
        cells = if (state.witch?.canPoison == false) emptyList() else state.cells,
        selectedId = state.selectedId,
        onSelect = actions::select,
        modifier = modifier.fillMaxWidth(),
    )
    state.confirmLabel?.let { label ->
        PrimaryButton(
            text = label.asString(),
            onClick = actions::confirm,
            enabled = state.canConfirm,
            danger = state.mode != NightMode.SEER,
        )
    }
    if (state.mode == NightMode.WITCH) {
        SecondaryButton(text = stringResource(R.string.nuit_witch_skip), onClick = actions::skipWitch)
    }
}

@Preview
@Composable
private fun NuitScreenPreview() {
    NuitScreen(
        state = NuitUiState(
            loading = false,
            role = Role.WEREWOLF,
            narration = "Les loups-garous se réveillent et choisissent une victime.",
            mode = NightMode.WOLVES,
            cells = listOf("Léa", "Tom", "Inès", "Hugo", "Sam").map { PlayerCell(it, it, null, selectable = true, danger = true) },
            selectedId = "Tom",
            confirmLabel = text(R.string.nuit_confirm_devour, "Tom"),
            canConfirm = true,
            info = text(R.string.nuit_info_wolves),
        ),
        actions = object : NuitActions {},
    )
}
