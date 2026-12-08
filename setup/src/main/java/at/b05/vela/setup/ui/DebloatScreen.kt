package at.b05.vela.setup.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.b05.vela.setup.Debloat
import at.b05.vela.setup.DebloatEntry
import at.b05.vela.setup.SetupState
import at.b05.vela.setup.TvOps
import at.b05.vela.setup.TvPackage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext

private data class DRow(val pkg: String, val label: String, val note: String, val recommended: Boolean, val disabledNow: Boolean)

/**
 * Debloat wie bei cleanyourtv: Liste fürs Modell laden (oder alle Apps), Häkchen = deaktivieren.
 * Es wird nichts deinstalliert – „wieder einschalten“ geht jederzeit.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebloatScreen(state: SetupState, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var packages by remember { mutableStateOf<List<TvPackage>>(emptyList()) }
    var models by remember { mutableStateOf<List<String>>(emptyList()) }
    var model by remember { mutableStateOf<String?>(null) }
    var entries by remember { mutableStateOf<List<DebloatEntry>>(emptyList()) }
    var allApps by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var pickModel by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val want = remember { mutableStateMapOf<String, Boolean>() } // pkg -> soll deaktiviert sein

    suspend fun loadModel(m: String) {
        loading = true
        error = null
        try {
            entries = runInterruptible(Dispatchers.IO) { Debloat.load(m) }
            model = m
            entries.forEach { e ->
                val p = packages.firstOrNull { it.pkg == e.pkg }
                if (p != null && e.recommended && !p.disabled) want[e.pkg] = true
            }
        } catch (t: Throwable) {
            error = "Liste „$m“ konnte nicht geladen werden: ${t.message}"
        }
        loading = false
    }

    LaunchedEffect(Unit) {
        try {
            packages = runInterruptible(Dispatchers.IO) { state.ops.packages() }
            packages.forEach { want[it.pkg] = it.disabled }
            models = runInterruptible(Dispatchers.IO) { Debloat.models() }
            val st = state.status
            val best = Debloat.bestMatch(models, st?.device.orEmpty(), st?.model.orEmpty(), st?.manufacturer.orEmpty())
            if (best != null) loadModel(best) else { allApps = true; loading = false }
        } catch (t: Throwable) {
            error = t.message ?: t.toString()
            allApps = true
            loading = false
        }
    }

    val byPkg = packages.associateBy { it.pkg }
    val rows: List<DRow> = if (allApps) {
        packages.filter { it.pkg !in TvOps.PROTECTED }
            .map { p -> DRow(p.pkg, p.label, if (p.system) "System" else "", false, p.disabled) }
    } else {
        entries.filter { it.pkg in byPkg && it.pkg !in TvOps.PROTECTED }.map { e ->
            val p = byPkg.getValue(e.pkg)
            DRow(e.pkg, p.label, e.note, e.recommended, p.disabled)
        }
    }.filter { query.isBlank() || it.label.contains(query, true) || it.pkg.contains(query, true) }

    val changes = packages.filter { p -> p.pkg !in TvOps.PROTECTED && (want[p.pkg] ?: p.disabled) != p.disabled }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Debloat") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") } },
            )
        },
        bottomBar = {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { confirm = true }, enabled = changes.isNotEmpty() && state.busy == null, modifier = Modifier.weight(1f)) {
                    Text(if (changes.isEmpty()) "Keine Änderungen" else "Übernehmen (${changes.size})")
                }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 16.dp)) {
            Text(
                "Häkchen = App am Fernseher deaktivieren. Nichts wird gelöscht; Haken entfernen schaltet wieder ein. " +
                    "Empfehlungen aus cleanyourtv (MIT-Lizenz).",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = !allApps, onClick = { allApps = false },
                    label = { Text(model?.let { "Liste: $it" } ?: "Modell-Liste", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.weight(1f, fill = false),
                )
                FilterChip(selected = allApps, onClick = { allApps = true }, label = { Text("Alle Apps") })
                TextButton(onClick = { pickModel = true }, enabled = models.isNotEmpty()) { Text("Modell …") }
            }
            OutlinedTextField(
                value = query, onValueChange = { query = it }, singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, null) }, placeholder = { Text("Suchen") },
                modifier = Modifier.fillMaxWidth(),
            )
            error?.let { Text(it, color = Color(0xFF6D3B00), modifier = Modifier.padding(vertical = 6.dp)) }
            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                if (!allApps && rows.isEmpty()) Text("Kein Paket dieser Liste ist auf dem Fernseher installiert.", Modifier.padding(top = 12.dp))
                LazyColumn(Modifier.fillMaxSize()) {
                    items(rows, key = { it.pkg }) { r ->
                        val checked = want[r.pkg] ?: r.disabledNow
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { want[r.pkg] = !checked }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = checked, onCheckedChange = { want[r.pkg] = it })
                            Column(Modifier.weight(1f)) {
                                Text(r.label, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(r.pkg, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (r.note.isNotBlank()) Text(r.note, fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                if (r.disabledNow) Text("aus", fontSize = 12.sp, color = Color(0xFF00796B), fontWeight = FontWeight.SemiBold)
                                if (!allApps) Text(if (r.recommended) "empfohlen" else "optional", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (pickModel) {
        var q by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pickModel = false },
            title = { Text("TV-Modell wählen") },
            text = {
                Column {
                    OutlinedTextField(value = q, onValueChange = { q = it }, singleLine = true, placeholder = { Text("z. B. chromecast, tcl, philips") })
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(models.filter { q.isBlank() || it.contains(q.trim(), true) }) { m ->
                            Text(
                                m, modifier = Modifier.fillMaxWidth().clickable {
                                    pickModel = false
                                    allApps = false
                                    model = m
                                    state.launch { loadModel(m) }
                                }.padding(vertical = 10.dp),
                                fontWeight = if (m == model) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pickModel = false }) { Text("Schließen") } },
        )
    }

    if (confirm) {
        val off = changes.filter { want[it.pkg] == true }
        val on = changes.filter { want[it.pkg] == false }
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Änderungen übernehmen?") },
            text = {
                Text(
                    buildString {
                        if (off.isNotEmpty()) append("Deaktivieren (${off.size}): ${off.joinToString { it.label }}\n\n")
                        if (on.isNotEmpty()) append("Wieder einschalten (${on.size}): ${on.joinToString { it.label }}")
                    }.trim()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    state.run("Debloat", timeoutMs = 600_000) {
                        val log = StringBuilder()
                        runInterruptible(Dispatchers.IO) {
                            off.forEach { log.appendLine("${it.pkg}: " + state.ops.setEnabled(it.pkg, false)) }
                            on.forEach { log.appendLine("${it.pkg}: " + state.ops.setEnabled(it.pkg, true)) }
                        }
                        packages = runInterruptible(Dispatchers.IO) { state.ops.packages() }
                        want.clear()
                        packages.forEach { want[it.pkg] = it.disabled }
                        "${off.size} deaktiviert, ${on.size} eingeschaltet\n$log"
                    }
                }) { Text("Übernehmen") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Abbrechen") } },
        )
    }
}
