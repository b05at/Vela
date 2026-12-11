package at.b05.vela.setup

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import at.b05.vela.setup.adb.AdbManager
import at.b05.vela.setup.adb.Discovery
import at.b05.vela.setup.adb.FoundTv
import io.github.muntashirakon.adb.AdbPairingRequiredException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Zustand der Setup-App (Verbindung, Status, Protokoll). */
class SetupState(private val ctx: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val prefs = ctx.getSharedPreferences("setup", Context.MODE_PRIVATE)
    private val adb by lazy { AdbManager.get(ctx) }
    val ops by lazy { TvOps(adb) }

    var host by mutableStateOf(prefs.getString("host", "") ?: "")
    var port by mutableStateOf(prefs.getString("port", "5555") ?: "5555")
    var pairPort by mutableStateOf("")
    var pairCode by mutableStateOf("")

    var connected by mutableStateOf(false)
    /** Über „Teilen“ empfangener Link (z. B. aus der ZDF-App), wartet auf den Editor. */
    var pendingShare by mutableStateOf<String?>(null)
    var busy by mutableStateOf<String?>(null)
    var progress by mutableStateOf<Float?>(null)
    var message by mutableStateOf<String?>(null)
    var status by mutableStateOf<TvStatus?>(null)
    val found = mutableStateListOf<FoundTv>()
    val log = mutableStateListOf<String>()

    private var discovery: Discovery? = null

    fun startDiscovery() {
        if (discovery != null) return
        discovery = Discovery(ctx) { list ->
            scope.launch {
                found.clear()
                found.addAll(list)
            }
        }.also { it.start() }
    }

    fun stopDiscovery() {
        discovery?.stop()
        discovery = null
    }

    private fun addLog(s: String) {
        if (s.isBlank()) return
        val t = SimpleDateFormat("HH:mm:ss", Locale.GERMAN).format(Date())
        log.add(0, "$t  $s")
        while (log.size > 200) log.removeAt(log.lastIndex)
    }

    /** Führt eine Aktion im Hintergrund aus, zeigt Fortschritt und Fehler verständlich an. */
    /** Kurze Erfolgsmeldung (verschwindet nach ein paar Sekunden). */
    var notice by mutableStateOf<String?>(null)
    private var noticeJob: kotlinx.coroutines.Job? = null

    private fun showNotice(text: String) {
        notice = text
        noticeJob?.cancel()
        noticeJob = scope.launch {
            kotlinx.coroutines.delay(5000)
            notice = null
        }
    }

    fun dismissMessage() {
        message = null
    }

    /**
     * Führt eine Aktion im Hintergrund aus, zeigt Fortschritt und Fehler verständlich an.
     * Mit Zeitlimit: hängt der Fernseher, wird die Aktion abgebrochen statt ewig „läuft“ anzuzeigen.
     */
    fun run(title: String, refresh: Boolean = true, timeoutMs: Long = 90_000, block: suspend () -> String?) {
        if (busy != null) return
        busy = title
        message = null
        scope.launch {
            try {
                val res = kotlinx.coroutines.withTimeout(timeoutMs) { block() }
                if (!res.isNullOrBlank()) addLog("$title: $res")
                busy = "Aktualisiere Status"
                if (refresh && connected) {
                    status = kotlinx.coroutines.withTimeoutOrNull(30_000) { runInterruptible(Dispatchers.IO) { ops.status() } } ?: status
                }
                showNotice("✓ $title erledigt")
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                message = "$title: keine Antwort vom Fernseher (Zeitlimit). Verbindung prüfen und erneut versuchen."
                addLog("$title: Zeitlimit")
            } catch (e: AdbPairingRequiredException) {
                message = "Der Fernseher verlangt eine Kopplung: am Fernseher „Gerät mit Kopplungscode koppeln“ öffnen und unten Port + Code eingeben."
                addLog("$title: Kopplung erforderlich")
            } catch (e: Throwable) {
                val m = e.message ?: e.javaClass.simpleName
                message = "$title fehlgeschlagen: $m"
                addLog("$title: Fehler: $m")
            } finally {
                busy = null
                progress = null
            }
        }
    }

    fun connect(h: String = host, p: String = port) {
        host = h.trim()
        port = p.trim()
        prefs.edit().putString("host", host).putString("port", port).apply()
        run("Verbinden") {
            runInterruptible(Dispatchers.IO) {
                runCatching { adb.disconnect() }
                val ok = adb.connect(host, port.toIntOrNull() ?: 5555)
                if (!ok && !adb.isConnected) throw IllegalStateException(
                    "Keine Verbindung. Am Fernseher „USB-Debugging zulassen?“ mit „Immer zulassen“ bestätigen und erneut versuchen."
                )
            }
            connected = true
            "verbunden mit $host:$port"
        }
    }

    fun pair(h: String = host) {
        host = h.trim()
        run("Koppeln", refresh = false) {
            val ok = runInterruptible(Dispatchers.IO) { adb.pair(host, pairPort.trim().toInt(), pairCode.trim()) }
            if (!ok) throw IllegalStateException("Kopplung abgelehnt – Code und Port prüfen")
            "gekoppelt – jetzt verbinden"
        }
    }

    fun disconnect() {
        scope.launch(Dispatchers.IO) { runCatching { adb.disconnect() } }
        connected = false
        status = null
    }

    fun refresh() = run("Status") { null }

    fun launch(block: suspend () -> Unit) {
        scope.launch { block() }
    }
}
