package de.vera.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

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
