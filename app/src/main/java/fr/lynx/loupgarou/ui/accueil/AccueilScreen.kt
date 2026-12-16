package fr.lynx.loupgarou.ui.accueil

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.lynx.loupgarou.BuildConfig
import fr.lynx.loupgarou.R
import fr.lynx.loupgarou.domain.Validation
import fr.lynx.loupgarou.domain.model.Avatar
import fr.lynx.loupgarou.ui.common.asString
import fr.lynx.loupgarou.ui.components.PlayerAvatar
import fr.lynx.loupgarou.ui.components.PrimaryButton
import fr.lynx.loupgarou.ui.components.SecondaryButton
import fr.lynx.loupgarou.ui.theme.LoupGarouTheme

@Composable
fun AccueilRoute(
    onOpenRooms: () -> Unit,
    onOpenHistorique: () -> Unit,
    viewModel: AccueilViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                AccueilEvent.OpenRooms -> onOpenRooms()
            }
        }
    }
    AccueilScreen(
        state = state,
        onPseudoChange = viewModel::onPseudoChange,
        onSelectAvatar = viewModel::onSelectAvatar,
        onRefreshAvatars = viewModel::loadAvatars,
        onPlay = viewModel::play,
        onOpenHistorique = onOpenHistorique,
        // Pas d'écran de règles : on ouvre la page officielle de l'éditeur dans le navigateur.
        onOpenRules = { uriHandler.openUri(BuildConfig.RULES_URL) },
    )
}

@Composable
fun AccueilScreen(
    state: AccueilUiState,
    onPseudoChange: (String) -> Unit,
    onSelectAvatar: (String) -> Unit,
    onRefreshAvatars: () -> Unit,
    onPlay: () -> Unit,
    onOpenHistorique: () -> Unit,
    onOpenRules: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text("🐺", style = MaterialTheme.typography.displayMedium)
        Text(stringResource(R.string.accueil_title), style = MaterialTheme.typography.displaySmall)
        Text(
            stringResource(R.string.accueil_tagline),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = state.pseudo,
            onValueChange = onPseudoChange,
            label = { Text(stringResource(R.string.accueil_pseudo_label)) },
            singleLine = true,
            isError = state.pseudoError != null,
            supportingText = {
                Text(
                    state.pseudoError?.asString()
                        ?: stringResource(R.string.accueil_pseudo_hint, Validation.PSEUDO_MIN, Validation.PSEUDO_MAX),
                )
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { if (state.canPlay) onPlay() }),
            modifier = Modifier.fillMaxWidth(),
        )

        Text(stringResource(R.string.accueil_choose_avatar), style = MaterialTheme.typography.titleMedium)
        AvatarPicker(state = state, onSelectAvatar = onSelectAvatar)
        if (state.avatarsOffline) {
            Text(
                stringResource(R.string.accueil_avatars_offline),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = onRefreshAvatars, enabled = !state.loadingAvatars) { Text(stringResource(R.string.accueil_more_avatars)) }

        PrimaryButton(text = stringResource(R.string.accueil_play), onClick = onPlay, enabled = state.canPlay, loading = state.saving)
        SecondaryButton(text = stringResource(R.string.accueil_history), onClick = onOpenHistorique)
        TextButton(onClick = onOpenRules) { Text(stringResource(R.string.accueil_rules)) }
    }
}

@Composable
private fun AvatarPicker(state: AccueilUiState, onSelectAvatar: (String) -> Unit) {
    if (state.avatars.isEmpty() && state.loadingAvatars) {
        CircularProgressIndicator()
        return
    }
    val previewName = state.pseudo.ifBlank { "?" }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        items(state.avatars, key = { it.seed }) { avatar ->
            PlayerAvatar(
                name = previewName,
                avatarUrl = avatar.url,
                seed = avatar.seed,
                size = 60.dp,
                selected = avatar.seed == state.selectedSeed,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onSelectAvatar(avatar.seed) },
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun AccueilScreenPreview() {
    LoupGarouTheme {
        AccueilScreen(
            state = AccueilUiState(
                pseudo = "Max",
                avatars = listOf(Avatar("a", null), Avatar("b", null), Avatar("c", null)),
                selectedSeed = "a",
            ),
            onPseudoChange = {}, onSelectAvatar = {}, onRefreshAvatars = {}, onPlay = {},
            onOpenHistorique = {}, onOpenRules = {},
        )
    }
}
