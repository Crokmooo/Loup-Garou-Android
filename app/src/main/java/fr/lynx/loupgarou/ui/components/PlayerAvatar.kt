package fr.lynx.loupgarou.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import fr.lynx.loupgarou.R
import kotlin.math.absoluteValue

private val FallbackColors = listOf(
    Color(0xFFE8A33D), Color(0xFF6C8EBF), Color(0xFF8FB573), Color(0xFFB86FB1),
    Color(0xFFD0705B), Color(0xFF4FA3A5), Color(0xFF9C8B6E), Color(0xFF7A7FC2),
)

/**
 * Avatar rond d'un joueur. L'image DiceBear est chargée (et mise en cache) par Coil ;
 * en dessous, une pastille colorée avec l'initiale sert d'avatar par défaut (hors ligne, API en panne).
 */
@Composable
fun PlayerAvatar(
    name: String,
    avatarUrl: String?,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    selected: Boolean = false,
    dimmed: Boolean = false,
    seed: String = name,
) {
    val fallback = remember(seed) { FallbackColors[seed.hashCode().absoluteValue % FallbackColors.size] }
    val ring = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    Box(
        modifier = modifier
            .size(size)
            .alpha(if (dimmed) 0.35f else 1f)
            .border(width = 3.dp, color = ring, shape = CircleShape)
            .clip(CircleShape)
            .background(fallback),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = name.firstOrNull()?.uppercase() ?: "?",
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = (size.value * 0.4f).sp,
        )
        if (avatarUrl != null) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = stringResource(R.string.player_avatar_description, name),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
