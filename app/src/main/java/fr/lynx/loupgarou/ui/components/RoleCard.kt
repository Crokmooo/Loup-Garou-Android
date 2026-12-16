package fr.lynx.loupgarou.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.lynx.loupgarou.R
import fr.lynx.loupgarou.domain.model.Role
import fr.lynx.loupgarou.ui.common.descriptionRes
import fr.lynx.loupgarou.ui.common.emoji
import fr.lynx.loupgarou.ui.common.labelRes

/**
 * Carte de rôle face cachée : on la retourne en maintenant un appui long,
 * elle se referme dès qu'on relâche (personne ne voit par-dessus l'épaule).
 */
@Composable
fun RoleCard(
    role: Role?,
    modifier: Modifier = Modifier,
    teammates: List<String> = emptyList(),
) {
    var revealed by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(
        targetValue = if (revealed) 180f else 0f,
        animationSpec = tween(durationMillis = 350),
        label = "roleCardFlip",
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .height(170.dp)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 12f * density
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onLongPress = { revealed = true },
                    onPress = {
                        tryAwaitRelease()
                        revealed = false
                    },
                )
            },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            if (rotation <= 90f) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🌙", fontSize = 40.sp)
                    Text(
                        stringResource(R.string.role_card_hold),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                // Face visible : on annule l'effet miroir de la rotation.
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.graphicsLayer { rotationY = 180f },
                ) {
                    Text(role?.emoji ?: "❔", fontSize = 40.sp)
                    Text(stringResource(role?.labelRes ?: R.string.role_card_unknown), style = MaterialTheme.typography.titleLarge)
                    Text(
                        role?.let { stringResource(it.descriptionRes) }.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )
                    if (teammates.isNotEmpty()) {
                        Text(
                            stringResource(R.string.role_card_pack, teammates.joinToString()),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }
        }
    }
}
