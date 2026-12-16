package fr.lynx.loupgarou.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import fr.lynx.loupgarou.R
import fr.lynx.loupgarou.domain.Validation
import fr.lynx.loupgarou.ui.common.UiText
import fr.lynx.loupgarou.ui.common.asString

@Immutable
/** [author] vaut null si le joueur n'est plus dans la room : l'écran affiche « ? ». */
data class ChatLine(val id: Long, val author: String?, val text: String, val mine: Boolean)

@Composable
fun ChatPanel(
    lines: List<ChatLine>,
    canWrite: Boolean,
    onSend: (String) -> Unit,
    modifier: Modifier = Modifier,
    closedHint: UiText? = null,
) {
    var draft by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val canSend = canWrite && Validation.normalizeChatMessage(draft) != null
    val send = {
        if (canSend) {
            onSend(draft)
            draft = ""
        }
    }

    LaunchedEffect(lines.lastOrNull()?.id) {
        if (lines.isNotEmpty()) listState.animateScrollToItem(lines.lastIndex)
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (lines.isEmpty()) {
                Text(
                    stringResource(R.string.chat_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(lines, key = { it.id }) { line ->
                    Row {
                        Text(
                            stringResource(R.string.chat_author, line.author ?: stringResource(R.string.common_unknown)),
                            fontWeight = FontWeight.Bold,
                            color = if (line.mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(line.text)
                    }
                }
            }
        }
        if (canWrite) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it.take(Validation.CHAT_MAX_LENGTH) },
                    placeholder = { Text(stringResource(R.string.chat_placeholder)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send() }),
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = send, enabled = canSend) { Text(stringResource(R.string.chat_send)) }
            }
        } else if (closedHint != null) {
            Text(
                closedHint.asString(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
