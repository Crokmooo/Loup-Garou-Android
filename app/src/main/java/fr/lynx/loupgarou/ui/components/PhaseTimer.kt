package fr.lynx.loupgarou.ui.components

import android.os.SystemClock
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import fr.lynx.loupgarou.ui.common.formatDuration
import fr.lynx.loupgarou.ui.theme.TimerTextStyle
import kotlinx.coroutines.delay

/**
 * Minuteur de phase. Il tient son propre état : chaque tic ne recompose que lui,
 * pas l'écran entier. [deadline] est en temps monotone (SystemClock.elapsedRealtime).
 */
@Composable
fun PhaseTimer(
    deadline: Long?,
    durationMs: Long,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) {
    if (deadline == null) return
    var remaining by remember(deadline) { mutableLongStateOf(deadline - SystemClock.elapsedRealtime()) }
    LaunchedEffect(deadline) {
        while (remaining > 0) {
            remaining = (deadline - SystemClock.elapsedRealtime()).coerceAtLeast(0)
            delay(250)
        }
    }
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(formatDuration((remaining + 999) / 1000), style = TimerTextStyle, color = color)
        if (durationMs > 0) {
            LinearProgressIndicator(
                progress = { (remaining.toFloat() / durationMs).coerceIn(0f, 1f) },
                modifier = Modifier.width(160.dp),
                color = color,
            )
        }
    }
}
