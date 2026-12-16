package fr.lynx.loupgarou.ui.components

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.lynx.loupgarou.R
import fr.lynx.loupgarou.ui.common.UiText
import fr.lynx.loupgarou.ui.common.asString

/** Une case de la grille : tout est déjà calculé par le ViewModel, la vue ne fait qu'afficher. */
@Immutable
data class PlayerCell(
    val id: String,
    val name: String,
    val avatarUrl: String?,
    val caption: UiText? = null,
    val selectable: Boolean = false,
    val dimmed: Boolean = false,
    val danger: Boolean = false,
    val isMe: Boolean = false,
)

@Composable
fun PlayerGrid(
    cells: List<PlayerCell>,
    modifier: Modifier = Modifier,
    selectedId: String? = null,
    onSelect: (String) -> Unit = {},
    onLongPress: ((String) -> Unit)? = null,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 88.dp),
        modifier = modifier,
        contentPadding = PaddingValues(8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Clé stable = id du joueur : seules les cases qui changent sont recomposées.
        items(cells, key = { it.id }) { cell ->
            PlayerCellView(
                cell = cell,
                selected = cell.id == selectedId,
                onClick = { if (cell.selectable) onSelect(cell.id) },
                onLongClick = onLongPress?.let { { it(cell.id) } },
            )
        }
    }
}

@Composable
private fun PlayerCellView(
    cell: PlayerCell,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(enabled = cell.selectable || onLongClick != null, onClick = onClick, onLongClick = onLongClick)
            .padding(4.dp),
    ) {
        PlayerAvatar(name = cell.name, avatarUrl = cell.avatarUrl, selected = selected, dimmed = cell.dimmed)
        Text(
            text = if (cell.isMe) stringResource(R.string.player_me, cell.name) else cell.name,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            color = if (cell.danger || selected && cell.danger) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
        )
        if (cell.caption != null) {
            Text(
                text = cell.caption.asString(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
