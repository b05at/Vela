package at.b05.vela.ui

import android.app.role.RoleManager
import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Dock
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.b05.vela.BuildConfig
import at.b05.vela.HomeOverrideService
import at.b05.vela.ScreenLockService
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.delay
import at.b05.vela.data.Apps
import at.b05.vela.data.HomeItem
import at.b05.vela.data.Images
import at.b05.vela.data.ItemType
import at.b05.vela.data.Links
import at.b05.vela.data.Look
import androidx.compose.material3.Switch
import at.b05.vela.data.Store
import at.b05.vela.update.AutoUpdate
import at.b05.vela.update.UpdateInfo
import at.b05.vela.update.Updater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface Screen {
    data object Main : Screen
    data object PickApps : Screen
    data class Wizard(val editId: String?, val shared: SharedLink?, val web: Boolean = false) : Screen
}

/** Hintergrundfarben ohne Rot. */
private val BgColors = listOf(
    0xFFE3F2FD, 0xFFF5F0E6, 0xFFE8F5E9, 0xFFECEFF1, 0xFFFFFFFF,
    0xFF0D1B2A, 0xFF263238, 0xFF004D40, 0xFF1A237E,
)

@Composable
fun SettingsRoot(
    store: Store,
    shared: SharedLink?,
    fromShare: Boolean,
    onSharedConsumed: () -> Unit,
    onClose: () -> Unit,
) {
    var screen by remember { mutableStateOf<Screen>(Screen.Main) }

    LaunchedEffect(shared) {
        if (shared != null) {
            screen = Screen.Wizard(null, shared)
            onSharedConsumed()
        }
    }

    when (val s = screen) {
        Screen.Main -> MainSettings(
            store = store,
            onPickApps = { screen = Screen.PickApps },
            onNewLink = { screen = Screen.Wizard(null, null) },
            onNewWeb = { screen = Screen.Wizard(null, null, web = true) },
            onEdit = { screen = Screen.Wizard(it.id, null) },
            onClose = onClose,
        )
        Screen.PickApps -> {
            BackHandler { screen = Screen.Main }
            AppPickerScreen(
                title = "Apps am Startbildschirm",
                onBack = { screen = Screen.Main },
                isChecked = { store.hasApp(it) },
                onToggle = { store.toggleApp(it) },
            )
        }
        is Screen.Wizard -> {
            val existing = s.editId?.let { id -> store.items.firstOrNull { it.id == id } }
            WizardScreen(
                store = store,
                existing = existing,
                shared = s.shared,
                webMode = s.web,
                onDone = { if (s.shared != null && fromShare) onClose() else screen = Screen.Main },
                onCancel = { if (s.shared != null && fromShare) onClose() else screen = Screen.Main },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun MainSettings(
    store: Store,
    onPickApps: () -> Unit,
    onNewLink: () -> Unit,
    onNewWeb: () -> Unit,
    onEdit: (HomeItem) -> Unit,
    onClose: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val look = store.look

    var isDefault by remember { mutableStateOf(Apps.isDefaultHome(ctx)) }
    val roleLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        isDefault = Apps.isDefaultHome(ctx)
    }
    val pickBg = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null) scope.launch {
            val p = withContext(Dispatchers.IO) { Images.importUri(ctx, u, "bg", 2560, jpeg = true) }
            if (p != null) store.updateLook { it.copy(bgImage = p, bgMode = "image") }
            else Toast.makeText(ctx, "Bild konnte nicht geladen werden", Toast.LENGTH_SHORT).show()
        }
    }

    var confirmDelete by remember { mutableStateOf<HomeItem?>(null) }
    var showPinDialog by remember { mutableStateOf(false) }

    // Updates
    val updater = remember { Updater(ctx) }
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    var updateMsg by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableStateOf<Float?>(null) }
    fun checkUpdate() {
        updateMsg = "Suche nach Updates …"
        scope.launch {
            try {
                update = updater.check()
                updateMsg = if (update == null) "Vela ist aktuell." else "Neue Version ${update?.version} verfügbar."
            } catch (e: Exception) {
                updateMsg = "Update-Prüfung fehlgeschlagen: ${e.message}"
            }
        }
    }
    LaunchedEffect(Unit) { checkUpdate() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Vela – Einstellungen") },
                actions = {
                    TextButton(onClick = onClose) {
                        Icon(Icons.Filled.Check, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Fertig")
                    }
                },
            )
        }
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            // ---- Standard-Launcher ----
            Section("Startbildschirm") {
                if (isDefault) {
                    Text("✓ Vela ist der Standard-Startbildschirm.", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
                } else {
                    Text("Vela ist noch nicht der Standard-Startbildschirm.")
                }
                OutlinedButton(onClick = {
                    val rm = ctx.getSystemService(RoleManager::class.java)
                    if (!isDefault && rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                        roleLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
                    } else {
                        runCatching { roleLauncher.launch(Intent(Settings.ACTION_HOME_SETTINGS)) }
                            .onFailure { roleLauncher.launch(Intent(Settings.ACTION_SETTINGS)) }
                    }
                }) { Text(if (isDefault) "Startbildschirm-App ändern" else "Als Startbildschirm festlegen") }
                Text(
                    (if (BuildConfig.IS_TV) "Einstellungen später öffnen: am Startbildschirm oben rechts „Einstellungen“ lange drücken. Apps verschieben: OK auf einer Kachel lange drücken. " else "Einstellungen später öffnen: am Startbildschirm die Uhr (oder, falls gewählt, das Dock) 3 Sekunden gedrückt halten ") +
                        "oder die App „Vela Einstellungen“ starten.",
                    fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // ---- Symbole ----
            Section("Symbole") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onPickApps, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Apps, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Apps wählen")
                    }
                    Button(onClick = onNewLink, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.Add, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Sprung-Symbol")
                    }
                }
                OutlinedButton(onClick = onNewWeb, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Language, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Webseite anheften")
                }
                if (store.items.isEmpty()) {
                    Text("Noch keine Symbole.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                store.items.forEachIndexed { index, item ->
                    ItemRow(
                        item = item,
                        canUp = index > 0,
                        canDown = index < store.items.lastIndex,
                        onUp = { store.move(item.id, -1) },
                        onDown = { store.move(item.id, 1) },
                        onEdit = { onEdit(item) },
                        onDelete = { confirmDelete = item },
                        onToggleDock = if (!BuildConfig.IS_TV && look.dockEnabled) ({
                            if (!store.setDock(item.id, !item.dock)) {
                                Toast.makeText(ctx, "Im Dock haben höchstens 5 Symbole Platz", Toast.LENGTH_SHORT).show()
                            }
                        }) else null,
                    )
                }
            }

            // ---- Home-Taste (nur TV) ----
            if (BuildConfig.IS_TV) HomeButtonSection()
            if (BuildConfig.IS_TV) StatusBarSection(store)
            if (!BuildConfig.IS_TV) LayoutSection(store)
            if (!BuildConfig.IS_TV) ScreenOffSection(store)

            // ---- Darstellung ----
            Section("Darstellung") {
                Text("Spalten")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..4).forEach { n ->
                        FilterChip(
                            selected = look.columns == n,
                            onClick = { store.updateLook { it.copy(columns = n) } },
                            label = { Text("$n", fontSize = 18.sp) },
                        )
                    }
                }
                Text("Kachelstil")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("color" to "Farbig", "light" to "Hell", "glass" to "Glas").forEach { (key, label) ->
                        FilterChip(
                            selected = look.tileStyle == key,
                            onClick = { store.updateLook { it.copy(tileStyle = key) } },
                            label = { Text(label, fontSize = 16.sp) },
                        )
                    }
                }
                Text("Symbolgröße")
                Slider(
                    value = look.iconScale, valueRange = 0.7f..1.5f,
                    onValueChange = { v -> store.updateLook { it.copy(iconScale = v) } },
                )
                Text("Schriftgröße")
                Slider(
                    value = look.textScale, valueRange = 0.8f..1.6f,
                    onValueChange = { v -> store.updateLook { it.copy(textScale = v) } },
                )
                SwitchRow("Beschriftung anzeigen", look.showLabels) { v -> store.updateLook { it.copy(showLabels = v) } }
                SwitchRow("Uhr anzeigen", look.showClock) { v -> store.updateLook { it.copy(showClock = v) } }
                SwitchRow("Datum anzeigen", look.showDate) { v -> store.updateLook { it.copy(showDate = v) } }
            }

            // ---- Hintergrund ----
            Section("Hintergrund") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    BgColors.forEach { c ->
                        val sel = look.bgMode == "color" && look.bgColor == c
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(c))
                                .border(
                                    BorderStroke(if (sel) 4.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else Color(0xFFB0BEC5)),
                                    RoundedCornerShape(12.dp),
                                )
                                .clickable { store.updateLook { it.copy(bgColor = c, bgMode = "color") } }
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    FilterChip(
                        selected = look.bgMode == "system",
                        onClick = { store.updateLook { it.copy(bgMode = "system") } },
                        label = { Text("Systemhintergrund") },
                    )
                    FilterChip(
                        selected = look.bgMode == "image",
                        onClick = {
                            if (look.bgImage.isNotBlank()) store.updateLook { it.copy(bgMode = "image") } else pickBg.launch("image/*")
                        },
                        label = { Text("Eigenes Foto") },
                    )
                }
                if (look.bgMode == "system") {
                    Text(
                        "Zeigt das Hintergrundbild von Android. Über den Knopf öffnest du die Hintergrund-Auswahl " +
                            "des Systems mit den mitgelieferten Bildern.",
                        fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = {
                        val ok = runCatching {
                            ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SET_WALLPAPER), "Hintergrund wählen"))
                        }.isSuccess
                        if (!ok) Toast.makeText(ctx, "Auf diesem Gerät gibt es keine Hintergrund-Auswahl", Toast.LENGTH_LONG).show()
                    }) { Text("Systemhintergrund ändern …") }
                }
                if (look.bgMode == "image") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { pickBg.launch("image/*") }) { Text("Anderes Foto …") }
                        OutlinedButton(onClick = { store.updateLook { it.copy(bgImage = "", bgMode = "color") } }) { Text("Foto entfernen") }
                    }
                }
                if (look.bgMode != "color") {
                    Text("Abdunkeln")
                    Slider(
                        value = look.bgDim, valueRange = 0f..0.6f,
                        onValueChange = { v -> store.updateLook { it.copy(bgDim = v) } },
                    )
                }
            }

            // ---- Schutz ----
            Section("Schutz") {
                Text(if (look.pin.isBlank()) "Die Einstellungen sind ohne PIN zugänglich." else "Die Einstellungen sind mit einer PIN geschützt.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showPinDialog = true }) {
                        Text(if (look.pin.isBlank()) "PIN festlegen" else "PIN ändern")
                    }
                    if (look.pin.isNotBlank()) {
                        OutlinedButton(onClick = { store.updateLook { it.copy(pin = "") } }) { Text("PIN entfernen") }
                    }
                }
            }

            // ---- Updates ----
            Section("Updates") {
                Text("Installierte Version: ${BuildConfig.VERSION_NAME}")
                var auto by remember { mutableStateOf(AutoUpdate.isEnabled(ctx)) }
                SwitchRow("Täglich automatisch aktualisieren", auto) { v ->
                    auto = v
                    AutoUpdate.setEnabled(ctx, v)
                }
                AutoUpdate.lastMessage?.let { Text(it, fontSize = 14.sp, color = MaterialTheme.colorScheme.error) }
                // Will Android eine Bestätigung, sofort anzeigen
                val confirm = AutoUpdate.pendingConfirm
                LaunchedEffect(confirm) {
                    if (confirm != null) {
                        runCatching { ctx.startActivity(confirm) }
                        AutoUpdate.pendingConfirm = null
                    }
                }
                updateMsg?.let { Text(it, fontSize = 14.sp) }
                progress?.let { LinearProgressIndicator(progress = { it }, modifier = Modifier.fillMaxWidth()) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { checkUpdate() }) { Text("Nach Updates suchen") }
                    val info = update
                    if (info != null && progress == null) {
                        Button(onClick = {
                            if (!updater.canInstall()) {
                                updater.openInstallPermissionSettings()
                            } else {
                                scope.launch {
                                    try {
                                        progress = 0f
                                        val f = updater.download(info) { p -> progress = p }
                                        progress = null
                                        // über den PackageInstaller: danach kann Vela sich ohne Rückfrage selbst aktualisieren
                                        runCatching { withContext(Dispatchers.IO) { AutoUpdate.installSession(ctx, f, info.version) } }
                                            .onFailure { updater.install(f) }
                                    } catch (e: Exception) {
                                        progress = null
                                        updateMsg = "Download fehlgeschlagen: ${e.message}"
                                    }
                                }
                            }
                        }) { Text("Installieren") }
                    }
                }
            }
            Spacer(Modifier.size(24.dp))
        }
    }

    confirmDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Symbol entfernen?") },
            text = { Text("„${item.label}“ wird vom Startbildschirm entfernt.") },
            confirmButton = { TextButton(onClick = { store.remove(item.id); confirmDelete = null }) { Text("Entfernen") } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Abbrechen") } },
        )
    }
    if (showPinDialog) {
        PinSetDialog(
            onDismiss = { showPinDialog = false },
            onSet = { pin -> store.updateLook { it.copy(pin = pin) }; showPinDialog = false },
        )
    }
}

@Composable
private fun ItemRow(
    item: HomeItem,
    canUp: Boolean,
    canDown: Boolean,
    onUp: () -> Unit,
    onDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onToggleDock: (() -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val subtitle = remember(item) {
        when (item.type) {
            ItemType.APP -> "App"
            ItemType.LINK -> when (item.packageName) {
                Links.BROWSER -> "Webseite · Browser"
                "" -> "Sprung"
                else -> "Sprung · " + Apps.appLabel(ctx, item.packageName)
            }
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .clickable(onClick = onEdit)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ItemIcon(item, 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(item.label, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onToggleDock != null) {
            IconButton(onClick = onToggleDock) {
                Icon(
                    Icons.Filled.Dock, if (item.dock) "Aus dem Dock nehmen" else "Ins Dock legen",
                    tint = if (item.dock) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                )
            }
        }
        IconButton(onClick = onUp, enabled = canUp) { Icon(Icons.Filled.KeyboardArrowUp, "Nach oben") }
        IconButton(onClick = onDown, enabled = canDown) { Icon(Icons.Filled.KeyboardArrowDown, "Nach unten") }
        // Bearbeiten: Tipp auf die Zeile; der Stift nur, wenn genug Platz ist
        if (onToggleDock == null) IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, "Bearbeiten") }
        IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Entfernen") }
    }
}

/** Vela TV: Home-Taste über die Bedienungshilfe übernehmen (wie Projectivy). */
@Composable
private fun HomeButtonSection() {
    val ctx = LocalContext.current
    var serviceOn by remember { mutableStateOf(HomeOverrideService.isServiceEnabled(ctx)) }
    var overrideOn by remember { mutableStateOf(HomeOverrideService.isOverrideOn(ctx)) }
    var showAdb by remember { mutableStateOf(false) }
    // Status regelmäßig prüfen (nach Rückkehr aus den Android-Einstellungen)
    LaunchedEffect(Unit) {
        while (true) {
            serviceOn = HomeOverrideService.isServiceEnabled(ctx)
            delay(1500)
        }
    }
    Section("Home-Taste") {
        Text(
            if (serviceOn) "✓ Bedienungshilfe ist aktiv." else "Damit die Home-Taste der Fernbedienung Vela öffnet, " +
                "muss die Bedienungshilfe „Vela TV – Home-Taste“ eingeschaltet werden.",
            color = if (serviceOn) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (serviceOn) FontWeight.SemiBold else FontWeight.Normal,
        )
        if (serviceOn) {
            SwitchRow("Home-Taste öffnet Vela", overrideOn) { v ->
                overrideOn = v
                HomeOverrideService.setOverrideOn(ctx, v)
            }
        }
        OutlinedButton(onClick = {
            val ok = runCatching {
                ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess
            if (!ok) Toast.makeText(ctx, "Bedienungshilfen nicht gefunden – bitte ADB verwenden", Toast.LENGTH_LONG).show()
        }) { Text(if (serviceOn) "Bedienungshilfen öffnen" else "Bedienungshilfe einschalten …") }
        Text(
            "Android warnt beim Einschalten, dass der Dienst Bildschirminhalte lesen kann. Vela nutzt ihn nur, " +
                "um zu erkennen, wann der Google-TV-Startbildschirm erscheint.",
            fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = { showAdb = !showAdb }) {
            Text(if (showAdb) "ADB-Befehle ausblenden" else "Lässt sich nicht einschalten? ADB-Befehle anzeigen")
        }
        if (showAdb) {
            SelectionContainer {
                Text(
                    HomeOverrideService.adbCommands(ctx),
                    fontFamily = FontFamily.Monospace, fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth().background(Color(0xFF263238), RoundedCornerShape(8.dp)).padding(12.dp),
                    color = Color.White,
                )
            }
        }
    }
}

/** Vela TV: Symbole der Statusleiste ein-/ausblenden und verschieben. */
@Composable
private fun StatusBarSection(store: Store) {
    val look = store.look
    Section("Statusleiste") {
        Text(
            "Symbole oben rechts am Startbildschirm. „Einstellungen“ bleibt immer sichtbar – lange drücken öffnet diese Vela-Einstellungen.",
            fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val all = look.barAll()
        all.forEachIndexed { i, key ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(Look.barLabel(key), fontSize = 17.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { moveBar(store, all, i, -1) }, enabled = i > 0) { Icon(Icons.Filled.KeyboardArrowUp, "Nach links") }
                IconButton(onClick = { moveBar(store, all, i, 1) }, enabled = i < all.lastIndex) { Icon(Icons.Filled.KeyboardArrowDown, "Nach rechts") }
                Switch(
                    checked = !look.barIsHidden(key),
                    enabled = key != "settings",
                    onCheckedChange = { on ->
                        val hidden = look.barHidden.split(',').map { it.trim() }.filter { it.isNotBlank() && it != key }
                        store.updateLook { it.copy(barHidden = (if (on) hidden else hidden + key).joinToString(",")) }
                    },
                )
            }
        }
        if (look.barOrder != Look.DEFAULT_BAR || look.barHidden.isNotBlank()) {
            TextButton(onClick = { store.updateLook { it.copy(barOrder = Look.DEFAULT_BAR, barHidden = "") } }) { Text("Zurücksetzen") }
        }
    }
}

private fun moveBar(store: Store, all: List<String>, index: Int, delta: Int) {
    val list = all.toMutableList()
    val j = index + delta
    if (j !in list.indices) return
    val x = list.removeAt(index)
    list.add(j, x)
    store.updateLook { it.copy(barOrder = list.joinToString(",")) }
}

/** Handy: Bildschirm per Doppeltipp ausschalten. */
@Composable
private fun ScreenOffSection(store: Store) {
    val ctx = LocalContext.current
    val look = store.look
    var serviceOn by remember { mutableStateOf(ScreenLockService.isEnabled(ctx)) }
    LaunchedEffect(Unit) {
        while (true) {
            serviceOn = ScreenLockService.isEnabled(ctx)
            delay(1500)
        }
    }
    Section("Bildschirm") {
        SwitchRow("Doppeltippen schaltet den Bildschirm aus", look.doubleTapLock) { on ->
            store.updateLook { it.copy(doubleTapLock = on) }
            if (on && !ScreenLockService.isEnabled(ctx)) {
                runCatching {
                    ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }
        if (look.doubleTapLock) {
            if (serviceOn) {
                Text("✓ Eingerichtet – doppelt auf eine freie Stelle am Startbildschirm tippen.", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
            } else {
                Text(
                    "Noch einmalig einschalten: Bedienungshilfen → „Vela – Bildschirm aus per Doppeltipp“ → an. " +
                        "Ist der Eintrag ausgegraut, zuerst in den App-Infos von Vela oben rechts (⋮) " +
                        "„Eingeschränkte Einstellungen zulassen“ wählen.",
                    fontSize = 14.sp,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        runCatching { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }) { Text("Bedienungshilfen") }
                    OutlinedButton(onClick = {
                        runCatching {
                            ctx.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:${ctx.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }) { Text("App-Infos") }
                }
            }
        }
    }
}

/** Handy: Dock, Zugang zu den Einstellungen und App-Übersicht. */
@Composable
private fun LayoutSection(store: Store) {
    val look = store.look
    Section("Dock & App-Übersicht") {
        SwitchRow("Dock unten anzeigen", look.dockEnabled) { v ->
            store.updateLook { it.copy(dockEnabled = v, settingsVia = if (!v) "clock" else it.settingsVia) }
        }
        if (look.dockEnabled) {
            Text(
                "Ins Dock legen: in der Symbol-Liste oben auf das Dock-Symbol neben einem Eintrag tippen (bis zu 5).",
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text("Einstellungen öffnen mit")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = look.settingsVia != "dock",
                    onClick = { store.updateLook { it.copy(settingsVia = "clock") } },
                    label = { Text("Uhr 3 s halten") },
                )
                FilterChip(
                    selected = look.settingsVia == "dock",
                    onClick = { store.updateLook { it.copy(settingsVia = "dock") } },
                    label = { Text("Dock 3 s halten") },
                )
            }
        }
        SwitchRow("App-Übersicht (alle Apps)", look.drawerEnabled) { v -> store.updateLook { it.copy(drawerEnabled = v) } }
        if (LocalConfiguration.current.smallestScreenWidthDp >= 600) {
            SwitchRow("System-Taskleiste am Startbildschirm ausblenden", look.hideTaskbar) { v -> store.updateLook { it.copy(hideTaskbar = v) } }
            Text(
                "Verhindert, dass sich auf Tablets (z. B. Lenovo) das Original-Dock einblendet. Vom unteren Rand wischen holt die Leiste kurz zurück.",
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (look.drawerEnabled) {
            Text(
                "Öffnen: am Startbildschirm nach oben wischen oder auf „Alle Apps“ tippen. " +
                    "In der Übersicht eine App lange drücken, um sie auf den Startbildschirm zu legen.",
                fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
