package fr.lynx.loupgarou.ui.jour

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
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.lynx.loupgarou.R
import fr.lynx.loupgarou.ui.common.asString
import fr.lynx.loupgarou.ui.common.text
import fr.lynx.loupgarou.ui.components.ChatPanel
import fr.lynx.loupgarou.ui.components.ConfirmDialog
import fr.lynx.loupgarou.ui.components.NarrationBanner
import fr.lynx.loupgarou.ui.components.PhaseTimer
import fr.lynx.loupgarou.ui.components.PlayerGrid
import fr.lynx.loupgarou.ui.components.PrimaryButton
import fr.lynx.loupgarou.ui.components.SecondaryButton
import fr.lynx.loupgarou.ui.components.VoteEntry
import fr.lynx.loupgarou.ui.components.VoteList
import fr.lynx.loupgarou.ui.theme.LoupGarouTheme

@Composable
fun JourRoute(onLeft: () -> Unit, viewModel: JourViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                JourEvent.Left -> onLeft()
            }
        }
    }
    JourScreen(state = state, actions = viewModel)
}

@Composable
fun JourScreen(state: JourUiState, actions: JourActions) {
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    BackHandler { confirmLeave = true }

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
        Text(stringResource(R.string.jour_title, state.day), style = MaterialTheme.typography.headlineMedium)
        state.announcements.forEach {
            Text(it.asString(), color = MaterialTheme.colorScheme.tertiary, textAlign = TextAlign.Center)
        }
        PhaseTimer(deadline = state.deadline, durationMs = state.durationMs, color = MaterialTheme.colorScheme.onSurface)
        NarrationBanner(state.narration)
        if (state.spectator) {
            Text(
                stringResource(R.string.jour_spectator),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        when (state.mode) {
            DayMode.VOTE -> {
                VoteList(
                    entries = state.voteEntries,
                    selectedId = state.selectedId,
                    onSelect = actions::select,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                state.myVoteName?.let { Text(stringResource(R.string.jour_my_vote, it), style = MaterialTheme.typography.labelLarge) }
            }
            DayMode.DEBATE -> {
                PlayerGrid(
                    cells = state.cells,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
                ChatPanel(
                    lines = state.chatLines,
                    canWrite = state.canChat,
                    onSend = actions::sendChat,
                    closedHint = state.chatHint,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
            else -> PlayerGrid(
                cells = state.cells,
                selectedId = state.selectedId,
                onSelect = actions::select,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }

        state.confirmLabel?.let { label ->
            PrimaryButton(
                text = label.asString(),
                onClick = actions::confirm,
                enabled = state.canConfirm,
                danger = state.mode == DayMode.HUNTER_SHOOT,
            )
        }
        if (state.canSkipDebate) SecondaryButton(text = stringResource(R.string.jour_skip_debate), onClick = actions::skipDebate)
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

@Preview(showBackground = true)
@Composable
private fun JourScreenPreview() {
    LoupGarouTheme {
        JourScreen(
            state = JourUiState(
                loading = false,
                day = 2,
                narration = "Le débat est clos : votez pour éliminer un suspect.",
                mode = DayMode.VOTE,
                announcements = listOf(
                    text(R.string.jour_announcement_role, "Tom", text(R.string.death_devoured), text(R.string.role_villager_article)),
                ),
                voteEntries = listOf(
                    VoteEntry("1", "Hugo", null, 3, true, true),
                    VoteEntry("2", "Inès", null, 1, true, false),
                    VoteEntry("3", "Léa", null, 0, true, false),
                ),
                confirmLabel = text(R.string.jour_vote_against, "Hugo"),
                canConfirm = true,
                selectedId = "1",
            ),
            actions = object : JourActions {},
        )
    }
}
