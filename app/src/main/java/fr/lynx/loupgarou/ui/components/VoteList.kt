package fr.lynx.loupgarou.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.lynx.loupgarou.R

@Immutable
data class VoteEntry(
    val id: String,
    val name: String,
    val avatarUrl: String?,
    val votes: Int,
    val selectable: Boolean,
    val leading: Boolean,
    val isMe: Boolean = false,
)

/** Liste des suspects avec le décompte des votes en direct. */
@Composable
fun VoteList(
    entries: List<VoteEntry>,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
    onSelect: (String) -> Unit = {},
) {
    LazyColumn(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items(entries, key = { it.id }) { entry ->
            val selected = entry.id == selectedId
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (entry.leading) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .border(
                        width = 2.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        shape = RoundedCornerShape(10.dp),
                    )
                    .clickable(enabled = entry.selectable) { onSelect(entry.id) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                PlayerAvatar(name = entry.name, avatarUrl = entry.avatarUrl, size = 36.dp)
                Spacer(Modifier.width(12.dp))
                Text(
                    if (entry.isMe) stringResource(R.string.player_me, entry.name) else entry.name,
                    modifier = Modifier.weight(1f),
                    fontWeight = if (entry.leading) FontWeight.Bold else FontWeight.Normal,
                )
                Text(
                    pluralStringResource(R.plurals.vote_count, entry.votes, entry.votes),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
