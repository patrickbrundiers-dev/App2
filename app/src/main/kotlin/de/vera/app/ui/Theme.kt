package de.vera.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val VeraColors = darkColorScheme(
    primary = Color(0xFFCDB6FF),
    onPrimary = Color(0xFF2A1B4D),
    primaryContainer = Color(0xFF3E2D66),
    onPrimaryContainer = Color(0xFFEBDDFF),
    secondary = Color(0xFFF2B8C6),
    background = Color(0xFF101014),
    surface = Color(0xFF16161C),
    surfaceVariant = Color(0xFF24232C),
    onSurfaceVariant = Color(0xFFC9C5D0),
    error = Color(0xFFFFB4AB),
)

@Composable
fun VeraTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = VeraColors, content = content)
}

/**
 * Design-Tokens (Navigation 3.0 §9.1): Abstände, Rundungen, Bildgrößen und Tippflächen an einer Stelle.
 * Farben stehen oben im Farbschema; Bildschirme benutzen nur diese Werte statt eigener Zahlen.
 */
object VeraDimens {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val screen = 16.dp
    val l = 24.dp
    val cardRadius = 16.dp
    val pillRadius = 24.dp
    val avatarSmall = 36.dp
    val avatarList = 52.dp
    val avatarProfile = 128.dp
    val touchMin = 48.dp
}

/** Zusätzliche Farb-Tokens, die das Material-Schema nicht hat. */
object VeraColorsExtra {
    /** Verlauf unten auf Bildkarten, damit Name und Text lesbar bleiben. */
    val cardScrim = Color(0xE6101014)
    val onScrim = Color(0xFFFFFFFF)
    val onScrimSecondary = Color(0xFFDDD8E4)
}
