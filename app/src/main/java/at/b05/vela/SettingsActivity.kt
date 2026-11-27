package at.b05.vela

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import at.b05.vela.ui.PinGate
import at.b05.vela.ui.SettingsRoot
import at.b05.vela.ui.SharedLink
import at.b05.vela.ui.VelaTheme

/** Einstellungen + Empfänger für geteilte Links („Als Symbol auf Vela“). */
class SettingsActivity : ComponentActivity() {

    private var unlocked by mutableStateOf(false)
    private var shared by mutableStateOf<SharedLink?>(null)
    private var fromShare by mutableStateOf(false)
    private var stoppedAt = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
        val store = VelaApp.store
        setContent {
            VelaTheme {
                if (store.look.pin.isNotBlank() && !unlocked) {
                    PinGate(
                        check = { it == store.look.pin },
                        onUnlocked = { unlocked = true },
                        onCancel = { finish() },
                    )
                } else {
                    SettingsRoot(
                        store = store,
                        shared = shared,
                        fromShare = fromShare,
                        onSharedConsumed = { shared = null },
                        onClose = { finish() },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(i: Intent?) {
        if (i?.action == Intent.ACTION_SEND) {
            val text = i.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            val subject = i.getStringExtra(Intent.EXTRA_SUBJECT)
            if (text.isNotBlank()) {
                fromShare = true
                shared = SharedLink(text, subject)
            }
        } else {
            fromShare = false
        }
    }

    override fun onStart() {
        super.onStart()
        // Nach mehr als einer Minute im Hintergrund wieder sperren (Bildauswahl o. ä. sperrt nicht)
        if (stoppedAt > 0 && SystemClock.elapsedRealtime() - stoppedAt > 60_000) unlocked = false
        stoppedAt = 0
    }

    override fun onStop() {
        super.onStop()
        stoppedAt = SystemClock.elapsedRealtime()
    }
}
