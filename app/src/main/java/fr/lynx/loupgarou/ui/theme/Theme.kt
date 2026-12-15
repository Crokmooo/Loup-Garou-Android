package fr.lynx.loupgarou.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.core.view.WindowCompat

private val LightColors = lightColorScheme(
    primary = Amber,
    onPrimary = Navy,
    secondary = Navy,
    onSecondary = Moon,
    tertiary = Blood,
    onTertiary = Moon,
    background = Parchment,
    onBackground = Navy,
    surface = Parchment,
    onSurface = Navy,
    surfaceVariant = Mist,
    onSurfaceVariant = Slate,
    outline = Navy,
)

private val DarkColors = darkColorScheme(
    primary = AmberLight,
    onPrimary = Navy,
    secondary = Moon,
    onSecondary = Navy,
    tertiary = BloodLight,
    onTertiary = Navy,
    background = NavyDeep,
    onBackground = Moon,
    surface = NavyDeep,
    onSurface = Moon,
    surfaceVariant = NavyLight,
    onSurfaceVariant = Mist.copy(alpha = 0.7f),
    outline = Moon,
)

/** Palette de nuit : toujours sombre, quel que soit le réglage du téléphone. */
private val NightColors = DarkColors.copy(
    background = Navy,
    surface = Navy,
    surfaceVariant = NavyLight,
)

/** Thème de l'app : suit le réglage clair/sombre du système. */
@Composable
fun LoupGarouTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = LoupGarouTypography,
        content = content,
    )
}

/** Les écrans de nuit restent sombres pour l'ambiance et la discrétion. */
@Composable
fun NightTheme(content: @Composable () -> Unit) {
    LightSystemBarIcons()
    MaterialTheme(colorScheme = NightColors, typography = LoupGarouTypography) {
        Surface(modifier = Modifier.fillMaxSize(), color = NightColors.background, content = content)
    }
}

/**
 * Force des icônes claires dans les barres système tant que l'écran de nuit est affiché
 * (sinon, en thème clair, elles seraient sombres sur fond sombre), puis restaure l'état précédent.
 */
@Composable
private fun LightSystemBarIcons() {
    if (LocalInspectionMode.current) return
    val view = LocalView.current
    DisposableEffect(view) {
        val window = view.context.findActivity()?.window ?: return@DisposableEffect onDispose {}
        val controller = WindowCompat.getInsetsController(window, view)
        val previousStatus = controller.isAppearanceLightStatusBars
        val previousNavigation = controller.isAppearanceLightNavigationBars
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
        onDispose {
            controller.isAppearanceLightStatusBars = previousStatus
            controller.isAppearanceLightNavigationBars = previousNavigation
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
