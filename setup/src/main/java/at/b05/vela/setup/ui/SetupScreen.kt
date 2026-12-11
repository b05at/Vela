package at.b05.vela.setup.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.b05.vela.setup.BuildConfig
import at.b05.vela.setup.SetupState
import at.b05.vela.setup.update.UpdateInfo
import at.b05.vela.setup.update.Updater
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

private val Ok = Color(0xFF00796B)

@Composable
fun Step(no: Int, title: String, done: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (done) Icon(Icons.Filled.CheckCircle, null, tint = Ok)
                else Text("$no", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, fontSize = 20.sp)
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(state: SetupState, onConfigure: () -> Unit, onDebloat: () -> Unit) {
    DisposableEffect(Unit) {
        state.startDiscovery()
        onDispose { state.stopDiscovery() }
    }
    var confirmDisable by remember { mutableStateOf(false) }
    var includeSetup by remember { mutableStateOf(false) }
    var showHelp by remember { mutableStateOf(false) }
    var showLog by remember { mutableStateOf(false) }
    val st = state.status
    val busy = state.busy != null

    // Selbst-Update über GitHub-Releases
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val updater = remember { Updater(ctx) }
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    var updProgress by remember { mutableStateOf<Float?>(null) }
    var updError by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { update = runCatching { updater.check() }.getOrNull() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Vela Setup") },
                actions = {
                    IconButton(onClick = { showHelp = true }) { Icon(Icons.Filled.Info, "Hilfe") }
                    if (state.connected) IconButton(onClick = { state.refresh() }, enabled = !busy) { Icon(Icons.Filled.Refresh, "Aktualisieren") }
                },
            )
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            if (busy) {
                Text("${state.busy} …", fontWeight = FontWeight.SemiBold)
                val p = state.progress
                if (p != null) LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.padding(4.dp))
            }
            update?.let { info ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Neue Version von Vela Setup: ${info.version} (installiert: ${BuildConfig.VERSION_NAME})", fontWeight = FontWeight.SemiBold)
                        updProgress?.let { p -> LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth()) }
                        updError?.let { Text(it, color = Color(0xFF6D3B00), fontSize = 13.sp) }
                        Button(onClick = {
                            if (!updater.canInstall()) {
                                updater.openInstallPermissionSettings()
                            } else scope.launch {
                                try {
                                    updError = null
                                    updProgress = 0f
                                    val f = updater.download(info) { p -> updProgress = p }
                                    updProgress = null
                                    updater.install(f)
                                } catch (e: Exception) {
                                    updProgress = null
                                    updError = "Update fehlgeschlagen: ${e.message}"
                                }
                            }
                        }, enabled = updProgress == null) { Text("Aktualisieren") }
                    }
                }
            }
            state.pendingShare?.let {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    Text(
                        "Geteilter Link wartet: " + it.take(80) + "\nSobald der Fernseher verbunden ist, öffnet sich der Editor.",
                        Modifier.padding(12.dp), fontSize = 14.sp,
                    )
                }
            }
            state.notice?.let {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFE0F2F1)), modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
                    Text(it, Modifier.padding(12.dp), color = Ok, fontWeight = FontWeight.SemiBold)
                }
            }
            state.message?.let {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF3E0)), modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(it, Modifier.weight(1f).padding(12.dp), color = Color(0xFF6D3B00))
                        IconButton(onClick = { state.dismissMessage() }) { Icon(Icons.Filled.Close, "Schließen", tint = Color(0xFF6D3B00)) }
                    }
                }
            }

            // ---------- 1. Verbinden ----------
            Step(1, if (state.connected) "Verbunden mit ${st?.model ?: state.host}" else "Fernseher verbinden", done = state.connected) {
                if (state.connected) {
                    Text("${state.host}:${state.port} · Android-API ${st?.sdk ?: "–"}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { state.disconnect() }) { Text("Trennen") }
                } else {
                    Text(
                        "Am Fernseher: Einstellungen → System → Info → 7× auf „Android TV OS-Build“ tippen. " +
                            "Dann unter System → Entwickleroptionen „USB-Debugging“ und „Kabelloses Debugging“ einschalten. " +
                            "Handy und Fernseher müssen im selben WLAN sein.",
                        fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (state.found.isNotEmpty()) {
                        Text("Gefunden:", fontWeight = FontWeight.SemiBold)
                        state.found.forEach { tv ->
                            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(tv.serial, fontWeight = FontWeight.SemiBold)
                                    Text(tv.host, fontSize = 14.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        tv.connectPort?.let { p ->
                                            Button(onClick = { state.connect(tv.host, p.toString()) }, enabled = !busy) { Text("Verbinden") }
                                        }
                                        tv.pairingPort?.let { p ->
                                            OutlinedButton(onClick = { state.host = tv.host; state.pairPort = p.toString() }, enabled = !busy) {
                                                Text("Koppeln (Port $p)")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Text("Suche nach Fernsehern mit „Kabellosem Debugging“ …", fontSize = 14.sp)
                    }

                    Text("Oder manuell:", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = state.host, onValueChange = { state.host = it }, label = { Text("IP-Adresse") },
                            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            modifier = Modifier.weight(2f),
                        )
                        OutlinedTextField(
                            value = state.port, onValueChange = { v -> state.port = v.filter { it.isDigit() } }, label = { Text("Port") },
                            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Button(onClick = { state.connect() }, enabled = !busy && state.host.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                        Text("Verbinden")
                    }
                    Text(
                        "Beim ersten Verbinden fragt der Fernseher „USB-Debugging zulassen?“ – „Immer zulassen“ ankreuzen. " +
                            "Neuere Geräte (z. B. Google TV Streamer) verlangen stattdessen eine Kopplung:",
                        fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = state.pairPort, onValueChange = { v -> state.pairPort = v.filter { it.isDigit() } },
                            label = { Text("Kopplungs-Port") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = state.pairCode, onValueChange = { v -> state.pairCode = v.filter { it.isDigit() }.take(6) },
                            label = { Text("Code (6-stellig)") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedButton(
                        onClick = { state.pair() },
                        enabled = !busy && state.host.isNotBlank() && state.pairPort.isNotBlank() && state.pairCode.length == 6,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Koppeln") }
                    Text(
                        "Kopplung: Am Fernseher unter Entwickleroptionen → Kabelloses Debugging → „Gerät mit Kopplungscode koppeln“. " +
                            "Danach mit der Adresse und dem Port verbinden, die dort unter „IP-Adresse und Port“ stehen.",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (state.connected) {
                // ---------- 2. Installieren ----------
                Step(2, "Vela TV installieren", done = st?.velaVersion != null) {
                    Text(if (st?.velaVersion != null) "Installiert: Version ${st.velaVersion}" else "Vela TV ist noch nicht installiert.")
                    Button(onClick = {
                        state.run("Vela TV installieren", timeoutMs = 600_000) {
                            state.busy = "Lade Vela TV von GitHub"
                            val (ver, apk) = runInterruptible(Dispatchers.IO) { state.ops.downloadVelaTv() }
                            state.busy = "Installiere Vela TV $ver"
                            runInterruptible(Dispatchers.IO) { state.ops.installVela(apk) { p -> state.progress = p } }
                            "Version $ver installiert"
                        }
                    }, enabled = !busy) { Text(if (st?.velaVersion != null) "Neueste Version installieren" else "Installieren") }
                }

                // ---------- 3. Startbildschirm ----------
                Step(3, "Als Startbildschirm festlegen", done = st?.velaIsHome == true && st.homeServiceOn) {
                    Text(
                        if (st?.velaIsHome == true) "✓ Home-Taste öffnet Vela." else "Home-Taste: ${st?.homeComponent?.ifBlank { "unbekannt" } ?: "–"}",
                        color = if (st?.velaIsHome == true) Ok else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        if (st?.homeServiceOn == true) "✓ Home-Tasten-Dienst aktiv (Sicherheitsnetz wie bei Projectivy)." else "Home-Tasten-Dienst ist aus.",
                        color = if (st?.homeServiceOn == true) Ok else MaterialTheme.colorScheme.onSurface,
                    )
                    Button(onClick = {
                        state.run("Startbildschirm festlegen") {
                            runInterruptible(Dispatchers.IO) {
                                state.ops.setVelaAsHome() + "\n" + state.ops.enableHomeService()
                            }
                        }
                    }, enabled = !busy && st?.velaVersion != null) { Text("Vela festlegen + Home-Dienst einschalten") }
                    Text(
                        "Erteilt Vela außerdem das Recht, den Home-Dienst nach Google-TV-Updates selbst wieder einzuschalten.",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // ---------- 4. System-Startbildschirm ----------
                val stock = st?.launchers?.filter { it.installed }.orEmpty()
                Step(4, "System-Startbildschirm abschalten", done = stock.isNotEmpty() && stock.all { it.disabled }) {
                    Text(
                        "Wie bei „cleanyourtv“: Der Google-Startbildschirm wird deaktiviert (nicht gelöscht). " +
                            "Hinweis: Die YouTube-Taste der Fernbedienung tut danach auf manchen Geräten nichts mehr. " +
                            "Dann gibt es keine Werbung und kein Aufblitzen mehr – die Home-Taste führt direkt zu Vela. Jederzeit umkehrbar.",
                        fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (stock.isEmpty()) Text("Kein bekannter System-Startbildschirm gefunden.")
                    stock.forEach { l ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(l.label, modifier = Modifier.weight(1f))
                            Text(if (l.disabled) "aus" else "an", color = if (l.disabled) Ok else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    val sw = st?.setupwraith
                    if (sw != null && sw.installed) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(sw.label, modifier = Modifier.weight(1f))
                            Text(if (sw.disabled) "aus" else "an", color = if (sw.disabled) Ok else MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                        }
                        if (!sw.disabled) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = includeSetup, onCheckedChange = { includeSetup = it })
                                Text("Auch „Google TV Einrichtung“ abschalten", modifier = Modifier.weight(1f))
                            }
                            Text(
                                "Nur nötig, wenn die Home-Taste sonst bei der Einrichtung landet (Vela Setup sagt es dir). " +
                                    "Achtung: Danach funktioniert Casten vom Handy auf diesen Fernseher nach einem Neustart nicht mehr. " +
                                    "Vela Setup prüft vorher, dass das WLAN nicht verloren geht.",
                                fontSize = 13.sp, color = Color(0xFF6D3B00),
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { confirmDisable = true },
                            enabled = !busy && st?.velaVersion != null &&
                                (stock.any { !it.disabled } || (includeSetup && sw?.installed == true && !sw.disabled)),
                        ) { Text("Abschalten") }
                        OutlinedButton(
                            onClick = { state.run("Wiederherstellen") { runInterruptible(Dispatchers.IO) { state.ops.restoreStockLaunchers() } } },
                            enabled = !busy && (stock.any { it.disabled } || sw?.disabled == true),
                        ) { Text("Wiederherstellen") }
                    }
                }

                // ---------- 5. Debloat ----------
                Step(5, "Debloat") {
                    Text(
                        "Unnötige Apps, Werbe- und Tracking-Dienste am Fernseher abschalten – mit den getesteten Listen " +
                            "von cleanyourtv für über 500 Modelle. Nichts wird gelöscht, alles lässt sich wieder einschalten.",
                        fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(onClick = onDebloat, enabled = !busy) { Text("Liste öffnen") }
                }

                // ---------- 6. Konfigurieren ----------
                Step(6, "Launcher einrichten") {
                    Text("Apps, Reihenfolge, Spalten, Kachelstil und Hintergrund bequem am Handy wählen und auf den Fernseher übertragen.")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onConfigure, enabled = !busy && st?.velaVersion != null) { Text("Einrichten") }
                        OutlinedButton(onClick = { state.run("Vela öffnen", refresh = false) { runInterruptible(Dispatchers.IO) { state.ops.openVela() } } }, enabled = !busy && st?.velaVersion != null) {
                            Text("Am TV öffnen")
                        }
                    }
                }
            }

            TextButton(onClick = { showLog = !showLog }) { Text(if (showLog) "Protokoll ausblenden" else "Protokoll anzeigen") }
            if (showLog) {
                state.log.forEach { Text(it, fontFamily = FontFamily.Monospace, fontSize = 12.sp) }
            }
            Spacer(Modifier.padding(16.dp))
        }
    }

    if (confirmDisable) {
        AlertDialog(
            onDismissRequest = { confirmDisable = false },
            title = { Text("System-Startbildschirm abschalten?") },
            text = {
                Text(
                    "Der Google-Startbildschirm wird deaktiviert, Vela wird der einzige Startbildschirm. " +
                        "Landet die Home-Taste danach nicht bei Vela, nimmt Vela Setup die Änderung automatisch zurück. " +
                        "Mit „Wiederherstellen“ ist alles wieder wie vorher."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmDisable = false
                    state.run("System-Startbildschirm abschalten") {
                        val changed = runInterruptible(Dispatchers.IO) { state.ops.disableStockLaunchers(includeSetup) }
                        "deaktiviert: " + changed.joinToString().ifBlank { "nichts zu tun" }
                    }
                }) { Text("Abschalten") }
            },
            dismissButton = { TextButton(onClick = { confirmDisable = false }) { Text("Abbrechen") } },
        )
    }
    if (showHelp) {
        AlertDialog(
            onDismissRequest = { showHelp = false },
            title = { Text("So funktioniert Vela Setup") },
            text = {
                Text(
                    "Vela Setup verbindet sich über „Android-Debugging“ im WLAN mit dem Fernseher – wie ein PC mit adb, nur ohne PC. " +
                        "Damit kann es Vela TV installieren, als Startbildschirm festlegen, den Google-Startbildschirm abschalten " +
                        "und die Kacheln einrichten.\n\nNach der Einrichtung kann das Debugging am Fernseher wieder ausgeschaltet werden."
                )
            },
            confirmButton = { TextButton(onClick = { showHelp = false }) { Text("OK") } },
        )
    }
}
