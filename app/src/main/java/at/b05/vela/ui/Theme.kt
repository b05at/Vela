package at.b05.vela.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Bewusst ohne Rot: Blau/Petrol/Orange sind auch bei Rot-Grün-Schwäche gut unterscheidbar.
private val Scheme = lightColorScheme(
    primary = Color(0xFF1565C0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E4FF),
    onPrimaryContainer = Color(0xFF0B2A5B),
    secondary = Color(0xFF00796B),
    secondaryContainer = Color(0xFFCDEFEA),
    tertiary = Color(0xFFEF6C00),
    error = Color(0xFFB35C00),
    background = Color(0xFFF5F7FA),
    surface = Color(0xFFF5F7FA),
    surfaceVariant = Color(0xFFE6EBF2),
)

@Composable
fun VelaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Scheme, content = content)
}
