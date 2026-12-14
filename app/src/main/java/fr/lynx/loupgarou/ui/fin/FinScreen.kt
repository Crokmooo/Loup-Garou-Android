package fr.lynx.loupgarou.ui.fin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.lynx.loupgarou.ui.components.PrimaryButton
import fr.lynx.loupgarou.ui.components.SecondaryButton
import fr.lynx.loupgarou.ui.theme.LoupGarouTheme

@Composable
fun FinRoute(onBackHome: () -> Unit, viewModel: FinViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                FinEvent.BackHome -> onBackHome()
            }
        }
    }
    FinScreen(state = state, actions = viewModel)
}

@Composable
fun FinScreen(state: FinUiState, actions: FinActions) {
    BackHandler { actions.backHome() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.loading) {
            CircularProgressIndicator()
            return@Column
        }
        Text(
            state.title,
            style = MaterialTheme.typography.displaySmall,
            color = if (state.iWon == false) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
        )
        Text(state.subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(state.rows, key = { it.id }) { row ->
                Text(
                    row.text,
                    fontWeight = if (row.isMe) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            item { Text("Résumé", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp)) }
            items(state.summary) { line ->
                Text(line, style = MaterialTheme.typography.bodySmall)
            }
        }

        PrimaryButton(text = "Rejouer", onClick = actions::replay)
        SecondaryButton(text = "Retour à l'accueil", onClick = actions::backHome)
    }
}

@Preview(showBackground = true)
@Composable
private fun FinScreenPreview() {
    LoupGarouTheme {
        FinScreen(
            state = FinUiState(
                loading = false,
                title = "Victoire !",
                subtitle = "Les villageois ont gagné",
                iWon = true,
                rows = listOf(
                    FinPlayerRow("1", "Max · Voyante · en vie", true, true),
                    FinPlayerRow("2", "Hugo · Loup-Garou · éliminé", false, false),
                ),
                summary = listOf("3 nuits · 2 votes du village"),
            ),
            actions = object : FinActions {},
        )
    }
}
