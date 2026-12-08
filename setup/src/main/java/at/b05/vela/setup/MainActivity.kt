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

    private val state by lazy { SetupState(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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
                when (screen) {
                    "config" -> ConfigScreen(state) { screen = "setup" }
                    "debloat" -> DebloatScreen(state) { screen = "setup" }
                    else -> SetupScreen(state, onConfigure = { screen = "config" }, onDebloat = { screen = "debloat" })
                }
            }
        }
    }
}
