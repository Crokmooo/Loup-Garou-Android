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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
            TextButton(onClick = { confirmLeave = true }) { Text("Quitter") }
            Spacer(Modifier.weight(1f))
            if (state.reconnecting) Text("Connexion…", style = MaterialTheme.typography.labelSmall)
        }
        if (state.loading) {
            CircularProgressIndicator()
            Text("Connexion à la room…")
            return@Column
        }

        Text("Room ${state.roomCode}", style = MaterialTheme.typography.headlineMedium)
        Text(
            "${state.playerCount} / ${state.maxPlayers} joueurs",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (state.isHost) {
            Text(
                "Appui long sur un joueur pour l'exclure.",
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
                Text(state.compositionSummary, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                Text(state.durationsSummary, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
        }

        SecondaryButton(
            text = "Partager le code",
            onClick = {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "Rejoins ma partie de Loup-Garou avec le code ${state.roomCode} !")
                }
                context.startActivity(Intent.createChooser(send, "Partager le code"))
            },
        )
        state.hint?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ErrorText(state.error)

        if (state.isHost) {
            PrimaryButton(text = "Lancer la partie", onClick = actions::start, enabled = state.canStart, loading = state.starting)
            if (state.canAddBot) TextButton(onClick = actions::addBot) { Text("Ajouter un bot (démo)") }
        } else {
            PrimaryButton(
                text = if (state.iAmReady) "Je ne suis plus prêt" else "Je suis prêt",
                onClick = actions::toggleReady,
            )
        }
    }

    if (confirmLeave) {
        ConfirmDialog(
            title = "Quitter la room ?",
            text = "Tu pourras la rejoindre à nouveau avec le code ${state.roomCode}.",
            confirmLabel = "Quitter",
            onConfirm = { confirmLeave = false; actions.leave() },
            onDismiss = { confirmLeave = false },
        )
    }
    kickId?.let { id ->
        val name = state.players.firstOrNull { it.id == id }?.name ?: return@let
        ConfirmDialog(
            title = "Exclure $name ?",
            text = "$name sera retiré de la room.",
            confirmLabel = "Exclure",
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
                    PlayerCell(id = "$i", name = name, avatarUrl = null, caption = if (i == 0) "★ Hôte" else "✓ Prêt")
                },
                playerCount = 4,
                maxPlayers = 8,
                compositionSummary = "2 loups · Voyante · Sorcière · 4 villageois",
                isHost = true,
                hint = "Encore 2 joueurs pour pouvoir lancer.",
            ),
            actions = object : LobbyActions {},
        )
    }
}
