package fr.lynx.loupgarou.ui.historique

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.lynx.loupgarou.ui.theme.LoupGarouTheme

@Composable
fun HistoriqueRoute(onBack: () -> Unit, viewModel: HistoriqueViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    HistoriqueScreen(state = state, onBack = onBack)
}

@Composable
fun HistoriqueScreen(state: HistoriqueUiState, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            TextButton(onClick = onBack) { Text("← Accueil") }
            Spacer(Modifier.weight(1f))
        }
        Text("Historique", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Parties : ${state.played}   Victoires : ${state.wins}",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!state.loading && state.items.isEmpty()) {
            Text("Aucune partie jouée pour l'instant.", modifier = Modifier.padding(24.dp))
        }
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(state.items, key = { it.id }) { item ->
                Text(
                    item.text,
                    color = if (item.won) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
        }
        Text(
            "Disponible hors ligne",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun HistoriqueScreenPreview() {
    LoupGarouTheme {
        HistoriqueScreen(
            state = HistoriqueUiState(
                loading = false, played = 2, wins = 1,
                items = listOf(PartieUi("1", "12/11 · Loup-Garou · Victoire", true), PartieUi("2", "10/11 · Voyante · Défaite", false)),
            ),
            onBack = {},
        )
    }
}
