package fr.lynx.loupgarou.ui.lobby

import android.content.Intent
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
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.lynx.loupgarou.R
import fr.lynx.loupgarou.domain.model.RoleComposition
import fr.lynx.loupgarou.ui.common.asString
import fr.lynx.loupgarou.ui.common.plural
import fr.lynx.loupgarou.ui.common.summary
import fr.lynx.loupgarou.ui.common.text
import fr.lynx.loupgarou.ui.components.ConfirmDialog
import fr.lynx.loupgarou.ui.components.ErrorText
import fr.lynx.loupgarou.ui.components.PlayerCell
import fr.lynx.loupgarou.ui.components.PlayerGrid
import fr.lynx.loupgarou.ui.components.PrimaryButton
import fr.lynx.loupgarou.ui.components.SecondaryButton
import fr.lynx.loupgarou.ui.theme.LoupGarouTheme

@Composable
fun LobbyRoute(onLeft: () -> Unit, viewModel: LobbyViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                LobbyEvent.Left -> onLeft()
            }
        }
    }
    LobbyScreen(state = state, actions = viewModel)
}

@Composable
fun LobbyScreen(state: LobbyUiState, actions: LobbyActions) {
    val context = LocalContext.current
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    var kickId by rememberSaveable { mutableStateOf<String?>(null) }
    BackHandler { confirmLeave = true }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = { confirmLeave = true }) { Text(stringResource(R.string.common_quit)) }
            Spacer(Modifier.weight(1f))
            if (state.reconnecting) Text(stringResource(R.string.lobby_reconnecting), style = MaterialTheme.typography.labelSmall)
        }
        if (state.loading) {
            CircularProgressIndicator()
            Text(stringResource(R.string.lobby_loading))
            return@Column
        }

        Text(stringResource(R.string.lobby_title, state.roomCode), style = MaterialTheme.typography.headlineMedium)
        Text(
            stringResource(R.string.lobby_player_count, state.playerCount, state.maxPlayers),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.isHost) {
            Text(
                stringResource(R.string.lobby_kick_hint),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // La grille prend la place disponible et se met à jour en temps réel.
        PlayerGrid(
            cells = state.players,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            onLongPress = if (state.isHost) { id -> kickId = id } else null,
        )

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(state.compositionSummary?.asString().orEmpty(), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                Text(state.durationsSummary?.asString().orEmpty(), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
        }

        val shareTitle = stringResource(R.string.lobby_share)
        val shareText = stringResource(R.string.lobby_share_text, state.roomCode)
        SecondaryButton(
            text = shareTitle,
            onClick = {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                context.startActivity(Intent.createChooser(send, shareTitle))
            },
        )
        state.hint?.let {
            Text(it.asString(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ErrorText(state.error)

        if (state.isHost) {
            PrimaryButton(text = stringResource(R.string.lobby_start), onClick = actions::start, enabled = state.canStart, loading = state.starting)
            if (state.canAddBot) TextButton(onClick = actions::addBot) { Text(stringResource(R.string.lobby_add_bot)) }
        } else {
            PrimaryButton(
                text = stringResource(if (state.iAmReady) R.string.lobby_not_ready else R.string.lobby_ready),
                onClick = actions::toggleReady,
            )
        }
    }

    if (confirmLeave) {
        ConfirmDialog(
            title = stringResource(R.string.lobby_leave_title),
            text = stringResource(R.string.lobby_leave_text, state.roomCode),
            confirmLabel = stringResource(R.string.common_quit),
            onConfirm = { confirmLeave = false; actions.leave() },
            onDismiss = { confirmLeave = false },
        )
    }
    kickId?.let { id ->
        val name = state.players.firstOrNull { it.id == id }?.name ?: return@let
        ConfirmDialog(
            title = stringResource(R.string.lobby_kick_title, name),
            text = stringResource(R.string.lobby_kick_text, name),
            confirmLabel = stringResource(R.string.lobby_kick_confirm),
            onConfirm = { kickId = null; actions.kick(id) },
            onDismiss = { kickId = null },
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LobbyScreenPreview() {
    LoupGarouTheme {
        LobbyScreen(
            state = LobbyUiState(
                loading = false,
                roomCode = "K7P2Q",
                players = listOf("Max", "Léa", "Tom", "Inès").mapIndexed { i, name ->
                    PlayerCell(
                        id = "$i", name = name, avatarUrl = null,
                        caption = text(if (i == 0) R.string.lobby_caption_host else R.string.lobby_caption_ready),
                    )
                },
                playerCount = 4,
                maxPlayers = 8,
                compositionSummary = RoleComposition(2, seer = true, witch = true, hunter = false, villagers = 4).summary(),
                isHost = true,
                hint = plural(R.plurals.lobby_hint_missing, 2),
            ),
            actions = object : LobbyActions {},
        )
    }
}
