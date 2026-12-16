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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.lynx.loupgarou.R
import fr.lynx.loupgarou.ui.common.UiText
import fr.lynx.loupgarou.ui.common.asString
import fr.lynx.loupgarou.ui.common.plural
import fr.lynx.loupgarou.ui.common.text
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
            state.title?.asString().orEmpty(),
            style = MaterialTheme.typography.displaySmall,
            color = if (state.iWon == false) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
        )
        Text(state.subtitle?.asString().orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant)

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(state.rows, key = { it.id }) { row ->
                Text(
                    row.text.asString(),
                    fontWeight = if (row.isMe) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            item { Text(stringResource(R.string.fin_summary_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp)) }
            items(state.summary) { line ->
                Text(line.asString(), style = MaterialTheme.typography.bodySmall)
            }
        }

        PrimaryButton(text = stringResource(R.string.fin_replay), onClick = actions::replay)
        SecondaryButton(text = stringResource(R.string.fin_back_home), onClick = actions::backHome)
    }
}

@Preview(showBackground = true)
@Composable
private fun FinScreenPreview() {
    LoupGarouTheme {
        FinScreen(
            state = FinUiState(
                loading = false,
                title = text(R.string.fin_victory),
                subtitle = text(R.string.camp_village_won),
                iWon = true,
                rows = listOf(
                    FinPlayerRow("1", text(R.string.fin_row, "Max", text(R.string.role_seer), text(R.string.fin_alive)), true, true),
                    FinPlayerRow("2", text(R.string.fin_row, "Hugo", text(R.string.role_werewolf), text(R.string.fin_eliminated)), false, false),
                ),
                summary = listOf(UiText.Joined(listOf(plural(R.plurals.fin_nights, 3), plural(R.plurals.fin_votes, 2)))),
            ),
            actions = object : FinActions {},
        )
    }
}
