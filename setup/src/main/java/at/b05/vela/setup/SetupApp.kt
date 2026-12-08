package at.b05.vela.setup

import android.app.Application
import io.github.muntashirakon.adb.PRNGFixes
import org.conscrypt.Conscrypt
import java.security.Security

class SetupApp : Application() {
    override fun onCreate() {
        super.onCreate()
        PRNGFixes.apply()
        // TLS 1.3 für Wireless Debugging (Kopplung + verschlüsselte Verbindung)
        runCatching { Security.insertProviderAt(Conscrypt.newProvider(), 1) }
    }
}
