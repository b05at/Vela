package at.b05.vela.setup

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import at.b05.vela.setup.ui.ConfigScreen
import at.b05.vela.setup.ui.DebloatScreen
import at.b05.vela.setup.ui.SetupScreen

class MainActivity : ComponentActivity() {

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    private fun handleShare(i: android.content.Intent?) {
        if (i?.action == android.content.Intent.ACTION_SEND) {
            i.getStringExtra(android.content.Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() }?.let { state.pendingShare = it }
        }
    }

    private val state by lazy { SetupState(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleShare(intent)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Color(0xFF1565C0),
                    primaryContainer = Color(0xFFD6E4FF),
                    secondary = Color(0xFF00796B),
                    background = Color(0xFFF5F7FA),
                    surface = Color(0xFFF5F7FA),
                )
            ) {
                var screen by remember { mutableStateOf("setup") }
                // Geteilter Link: sobald verbunden, direkt in „Launcher einrichten“ → Editor
                androidx.compose.runtime.LaunchedEffect(state.pendingShare, state.connected, state.status) {
                    if (state.pendingShare != null && state.connected && state.status?.velaVersion != null) screen = "config"
                }
                when (screen) {
                    "config" -> ConfigScreen(state) { screen = "setup" }
                    "debloat" -> DebloatScreen(state) { screen = "setup" }
                    else -> SetupScreen(state, onConfigure = { screen = "config" }, onDebloat = { screen = "debloat" })
                }
            }
        }
    }
}
