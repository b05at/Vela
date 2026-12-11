package at.b05.vela.setup.ui

import android.graphics.BitmapFactory
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import java.io.ByteArrayOutputStream
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.b05.vela.setup.SetupState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal data class TvApp(val pkg: String, val cls: String, val label: String, val icon: ImageBitmap?)

/** Dunkle Hintergründe im Apple-TV-Stil (ohne Rot). */
private val TvBackgrounds = listOf(
    0xFF161A22 to "Graphit", 0xFF0D1B2A to "Nachtblau", 0xFF14231D to "Tanne",
    0xFF231E2E to "Pflaume", 0xFF000000 to "Schwarz", 0xFF2B2F36 to "Schiefer",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ConfigScreen(state: SetupState, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var apps by remember { mutableStateOf<List<TvApp>>(emptyList()) }
    val items = remember { mutableStateListOf<JSONObject>() }
    var look by remember { mutableStateOf(JSONObject()) }
    var showAdd by remember { mutableStateOf(false) }
    // Sprung-Symbol-Editor: null = zu; editIndex -1 = neu
    var editIndex by remember { mutableStateOf<Int?>(null) }
    var editText by remember { mutableStateOf<String?>(null) }

    fun lookSet(key: String, value: Any) {
        look = JSONObject(look.toString()).put(key, value)
    }

    LaunchedEffect(Unit) {
        try {
            val (cfg, appArr) = runInterruptible(Dispatchers.IO) { state.ops.readConfig() to state.ops.readApps() }
            items.clear()
            val arr = cfg.optJSONArray("items") ?: JSONArray()
            for (i in 0 until arr.length()) items.add(arr.getJSONObject(i))
            look = cfg.optJSONObject("look") ?: JSONObject()
            apps = withContext(Dispatchers.Default) {
                (0 until appArr.length()).map { i ->
                    val o = appArr.getJSONObject(i)
                    val icon = o.optString("icon").takeIf { it.isNotBlank() }?.let { b ->
                        runCatching {
                            val bytes = Base64.decode(b, Base64.DEFAULT)
                            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                        }.getOrNull()
                    }
                    TvApp(o.optString("pkg"), o.optString("cls"), o.optString("label"), icon)
                }
            }
        } catch (e: Throwable) {
            error = e.message ?: e.toString()
        }
        loading = false
    }

    val ctx = LocalContext.current
    var uploadProgress by remember { mutableStateOf<Float?>(null) }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            state.run("Hintergrund hochladen", refresh = false, timeoutMs = 300_000) {
                val jpeg = runInterruptible(Dispatchers.IO) { scaledJpeg(ctx, uri) }
                uploadProgress = 0f
                val res = runInterruptible(Dispatchers.IO) { state.ops.uploadBackground(jpeg) { p -> uploadProgress = p } }
                uploadProgress = null
                // lokale Konfiguration nachziehen, damit „Übertragen“ den Hintergrund nicht überschreibt
                val fresh = runInterruptible(Dispatchers.IO) { state.ops.readConfig() }.optJSONObject("look")
                look = JSONObject(look.toString())
                    .put("bgMode", "image")
                    .put("bgImage", fresh?.optString("bgImage") ?: "image")
                res
            }
        }
    }

    LaunchedEffect(loading, state.pendingShare) {
        val shared = state.pendingShare
        if (!loading && error == null && shared != null) {
            state.pendingShare = null
            editText = shared
            editIndex = -1
        }
    }
    editIndex?.let { idx ->
        LinkEditor(
            existing = items.getOrNull(idx),
            initialText = editText,
            apps = apps,
            onSave = { o ->
                if (idx in items.indices) items[idx] = o else items.add(o)
                editIndex = null
                editText = null
            },
            onCancel = { editIndex = null; editText = null },
        )
        return
    }

    fun iconFor(item: JSONObject): ImageBitmap? = apps.firstOrNull { it.pkg == item.optString("pkg") }?.icon

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Launcher einrichten") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") } },
            )
        },
        bottomBar = {
            if (!loading && error == null) {
                Button(
                    onClick = {
                        val cfg = JSONObject().put("items", JSONArray(items.map { it })).put("look", look)
                        state.run("Auf Fernseher übertragen") {
                            runInterruptible(Dispatchers.IO) { state.ops.writeConfig(cfg); state.ops.openVela() }
                            "${items.size} Symbole übertragen"
                        }
                        onBack()
                    },
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                ) { Text("Auf Fernseher übertragen", fontSize = 17.sp) }
            }
        },
    ) { pad ->
        if (loading) {
            Box(Modifier.padding(pad).fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        error?.let {
            Text("Konfiguration konnte nicht gelesen werden:\n$it\n\nBitte Vela TV über Schritt 2 aktualisieren.", Modifier.padding(pad).padding(16.dp))
            return@Scaffold
        }
        if (showAdd) {
            val chosen = items.map { it.optString("pkg") }.toSet()
            Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Apps am Fernseher", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    Button(onClick = { showAdd = false }) { Text("Fertig") }
                }
                apps.forEach { app ->
                    val on = app.pkg in chosen
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            if (on) items.removeAll { it.optString("pkg") == app.pkg && it.optString("type") == "APP" }
                            else items.add(newAppItem(app))
                        }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIcon(app.icon, 40)
                        Spacer(Modifier.width(12.dp))
                        Text(app.label, modifier = Modifier.weight(1f), fontSize = 17.sp)
                        Switch(checked = on, onCheckedChange = {
                            if (on) items.removeAll { it.optString("pkg") == app.pkg && it.optString("type") == "APP" }
                            else items.add(newAppItem(app))
                        })
                    }
                }
            }
            return@Scaffold
        }

        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section("Symbole (Reihenfolge wie am Fernseher)") {
                if (items.isEmpty()) Text("Noch keine Symbole.")
                items.forEachIndexed { i, item ->
                    val isLink = item.optString("type") == "LINK"
                    Row(
                        Modifier.then(if (isLink) Modifier.clickable { editText = null; editIndex = i } else Modifier),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (item.optString("iconMode") == "SYMBOL") SymbolBox(item.optString("symbol"), item.optLong("color", VelaColors.first()), 36.dp)
                        else AppIcon(iconFor(item), 36)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.optString("label"), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (isLink) Text(
                                when (item.optString("pkg")) {
                                    "@browser" -> "Webseite · tippen zum Bearbeiten"
                                    else -> "Sprung-Symbol · tippen zum Bearbeiten"
                                },
                                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { if (i > 0) { val x = items.removeAt(i); items.add(i - 1, x) } }, enabled = i > 0) {
                            Icon(Icons.Filled.KeyboardArrowUp, "Nach oben")
                        }
                        IconButton(onClick = { if (i < items.lastIndex) { val x = items.removeAt(i); items.add(i + 1, x) } }, enabled = i < items.lastIndex) {
                            Icon(Icons.Filled.KeyboardArrowDown, "Nach unten")
                        }
                        IconButton(onClick = { items.removeAt(i) }) { Icon(Icons.Filled.Close, "Entfernen") }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showAdd = true }) {
                        Icon(Icons.Filled.Add, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Apps wählen")
                    }
                    androidx.compose.material3.OutlinedButton(onClick = { editText = null; editIndex = -1 }) {
                        Text("Sprung-Symbol / Webseite")
                    }
                }
            }

            Section("Darstellung") {
                Text("Spalten")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (3..6).forEach { n ->
                        FilterChip(selected = look.optInt("columns", 5) == n, onClick = { lookSet("columns", n) }, label = { Text("$n") })
                    }
                }
                Text("Kachelstil (ohne TV-Banner)")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("color" to "Farbig", "light" to "Hell", "glass" to "Glas").forEach { (k, l) ->
                        FilterChip(selected = look.optString("tileStyle", "color") == k, onClick = { lookSet("tileStyle", k) }, label = { Text(l) })
                    }
                }
                Text("Schriftgröße")
                Slider(
                    value = look.optDouble("textScale", 1.0).toFloat(), valueRange = 0.8f..1.6f,
                    onValueChange = { lookSet("textScale", it.toDouble()) },
                )
                SwitchLine("Namen immer anzeigen", look.optBoolean("showLabels", true)) { lookSet("showLabels", it) }
                SwitchLine("Uhr anzeigen", look.optBoolean("showClock", true)) { lookSet("showClock", it) }
                SwitchLine("Datum anzeigen", look.optBoolean("showDate", true)) { lookSet("showDate", it) }
            }

            Section("Statusleiste") {
                Text("Symbole oben rechts am Fernseher – ein-/ausblenden und verschieben. „Einstellungen“ bleibt immer sichtbar (lange drücken öffnet Vela).", fontSize = 13.sp)
                val barItems = listOf("inputs", "network", "adblock", "sleep", "settings")
                val all = look.optString("barOrder").split(',').map { it.trim() }.filter { it in barItems }.distinct().toMutableList()
                barItems.forEachIndexed { idx, k -> if (k !in all) all.add(minOf(idx, all.size), k) }
                val hidden = look.optString("barHidden").split(',').map { it.trim() }.filter { it.isNotBlank() }
                all.forEachIndexed { i, key ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            when (key) {
                                "inputs" -> "Eingänge (nur bei Fernsehern mit HDMI)"
                                "network" -> "Netzwerk"
                                "sleep" -> "Schlaf-Timer"
                                "adblock" -> "Werbeblocker (AdGuard DNS)"
                                else -> "Einstellungen"
                            },
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = {
                            val l = all.toMutableList(); val x = l.removeAt(i); l.add(i - 1, x); lookSet("barOrder", l.joinToString(","))
                        }, enabled = i > 0) { Icon(Icons.Filled.KeyboardArrowUp, "Nach links") }
                        IconButton(onClick = {
                            val l = all.toMutableList(); val x = l.removeAt(i); l.add(i + 1, x); lookSet("barOrder", l.joinToString(","))
                        }, enabled = i < all.lastIndex) { Icon(Icons.Filled.KeyboardArrowDown, "Nach rechts") }
                        Switch(
                            checked = key !in hidden,
                            enabled = key != "settings",
                            onCheckedChange = { on ->
                                val h = hidden.filter { it != key }
                                lookSet("barHidden", (if (on) h else h + key).joinToString(","))
                            },
                        )
                    }
                }
            }

            Section("Hintergrund") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    TvBackgrounds.forEach { (c, name) ->
                        val sel = look.optString("bgMode", "color") == "color" && look.optLong("bgColor") == c
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(Color(c))
                                    .border(BorderStroke(if (sel) 4.dp else 1.dp, if (sel) MaterialTheme.colorScheme.primary else Color(0xFFB0BEC5)), RoundedCornerShape(12.dp))
                                    .clickable { look = JSONObject(look.toString()).put("bgColor", c).put("bgMode", "color") }
                            )
                            Text(name, fontSize = 12.sp)
                        }
                    }
                }
                FilterChip(
                    selected = look.optString("bgMode") == "system",
                    onClick = { lookSet("bgMode", "system") },
                    label = { Text("Systemhintergrund des Fernsehers") },
                )
                val hasPhoto = look.optString("bgImage").isNotBlank()
                if (hasPhoto) {
                    FilterChip(
                        selected = look.optString("bgMode") == "image",
                        onClick = { lookSet("bgMode", "image") },
                        label = { Text("Eigenes Foto") },
                    )
                }
                uploadProgress?.let { p -> androidx.compose.material3.LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth()) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { pickPhoto.launch("image/*") },
                        enabled = state.busy == null,
                    ) { Text(if (hasPhoto) "Anderes Foto hochladen" else "Foto vom Handy hochladen") }
                    if (hasPhoto) {
                        androidx.compose.material3.OutlinedButton(
                            onClick = {
                                state.run("Hintergrund löschen", refresh = false) {
                                    val res = runInterruptible(Dispatchers.IO) { state.ops.clearBackground() }
                                    look = JSONObject(look.toString()).put("bgImage", "").put("bgMode", "color")
                                    res
                                }
                            },
                            enabled = state.busy == null,
                        ) { Text("Foto löschen") }
                    }
                }
                if (look.optString("bgMode") != "color") {
                    Text("Abdunkeln")
                    Slider(
                        value = look.optDouble("bgDim", 0.15).toFloat(), valueRange = 0f..0.6f,
                        onValueChange = { lookSet("bgDim", it.toDouble()) },
                    )
                }
            }
            Spacer(Modifier.padding(8.dp))
        }
    }
}

private fun newAppItem(app: TvApp): JSONObject = JSONObject()
    .put("id", UUID.randomUUID().toString())
    .put("type", "APP")
    .put("label", app.label)
    .put("pkg", app.pkg)
    .put("cls", app.cls)
    .put("uri", "")
    .put("iconMode", "DEFAULT")
    .put("symbol", "")
    .put("color", 0xFF1565C0)
    .put("image", "")

@Composable
private fun AppIcon(img: ImageBitmap?, sizeDp: Int) {
    if (img != null) Image(img, null, Modifier.size(sizeDp.dp).clip(RoundedCornerShape(8.dp)))
    else Box(Modifier.size(sizeDp.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFFCFD8DC)))
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Color.White), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun SwitchLine(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Foto verkleinern (max. 2560 px) und als JPEG für den Fernseher vorbereiten. */
private fun scaledJpeg(ctx: Context, uri: Uri): ByteArray {
    val bmp = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri), ImageDecoder.OnHeaderDecodedListener { decoder, info, _ ->
        val w = info.size.width
        val h = info.size.height
        val scale = minOf(1f, 2560f / maxOf(w, h).coerceAtLeast(1))
        if (scale < 1f) decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    })
    val bos = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.JPEG, 88, bos)
    return bos.toByteArray()
}
