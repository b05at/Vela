package at.b05.vela.ui

import android.net.Uri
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.b05.vela.data.Apps
import at.b05.vela.data.HomeItem
import at.b05.vela.data.IconMode
import at.b05.vela.data.Images
import at.b05.vela.data.ItemType
import at.b05.vela.data.LinkTarget
import at.b05.vela.data.Links
import at.b05.vela.data.Store
import at.b05.vela.data.fetchBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Was aus einer anderen App geteilt wurde (z. B. ZDF-App → Teilen → Vela). */
data class SharedLink(val text: String, val subject: String?)

private enum class IconChoice { DEFAULT, FAVICON, THUMB, SYMBOL, CUSTOM }

/**
 * Assistent für eigene Symbole:
 * 1. Link (geteilt, eingefügt oder getippt) wird ausgelesen,
 * 2. Ziel-App wird erkannt (änderbar, „Ausprobieren“),
 * 3. Name + Symbol: Standard-Symbol der App, Vorschaubild der Seite, eingebautes Symbol oder eigenes Bild.
 * Bearbeiten bestehender Einträge (auch Apps) startet direkt bei Schritt 3.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WizardScreen(
    store: Store,
    existing: HomeItem?,
    shared: SharedLink?,
    webMode: Boolean = false,
    onDone: () -> Unit,
    onCancel: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val isApp = existing?.type == ItemType.APP
    // Webseite anheften: öffnet immer im Standardbrowser, Schritt „Ziel-App“ entfällt
    val web = webMode || existing?.packageName == Links.BROWSER

    var step by remember { mutableIntStateOf(if (existing != null) 3 else 1) }
    var linkText by remember { mutableStateOf(existing?.uri ?: shared?.text.orEmpty()) }
    var linkError by remember { mutableStateOf<String?>(null) }
    var uri by remember { mutableStateOf(existing?.uri.orEmpty()) }
    var targets by remember { mutableStateOf<List<LinkTarget>>(emptyList()) }
    var targetsLoading by remember { mutableStateOf(false) }
    var targetPkg by remember { mutableStateOf(if (web) Links.BROWSER else existing?.packageName.orEmpty()) }
    var pickingApp by remember { mutableStateOf(false) }

    var name by remember { mutableStateOf(existing?.label.orEmpty()) }
    var nameEdited by remember { mutableStateOf(existing != null) }
    var thumbPath by remember { mutableStateOf<String?>(null) }
    var favPath by remember { mutableStateOf<String?>(null) }
    var metaLoading by remember { mutableStateOf(false) }

    var choice by remember {
        mutableStateOf(
            when (existing?.iconMode) {
                IconMode.SYMBOL -> IconChoice.SYMBOL
                IconMode.IMAGE -> IconChoice.CUSTOM
                else -> IconChoice.DEFAULT
            }
        )
    }
    var symbol by remember { mutableStateOf(existing?.symbol?.ifBlank { null } ?: "tv") }
    var color by remember { mutableLongStateOf(existing?.color ?: Symbols.colors.first()) }
    var customPath by remember { mutableStateOf(if (existing?.iconMode == IconMode.IMAGE) existing?.imagePath.orEmpty() else "") }

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null) scope.launch {
            val p = withContext(Dispatchers.IO) { Images.importUri(ctx, u, "icons", 512) }
            if (p != null) {
                val previous = customPath
                if (previous.isNotBlank() && previous != existing?.imagePath) Images.delete(previous)
                customPath = p
                choice = IconChoice.CUSTOM
            }
            else Toast.makeText(ctx, "Bild konnte nicht geladen werden", Toast.LENGTH_SHORT).show()
        }
    }

    fun loadTargets(u: String) {
        targetsLoading = true
        scope.launch {
            val list = withContext(Dispatchers.IO) { Links.targets(ctx, u) }
            targets = list
            if (targetPkg.isBlank() || list.none { it.packageName == targetPkg }) {
                if (existing == null || targetPkg.isBlank()) {
                    targetPkg = list.firstOrNull { it.kind == LinkTarget.Kind.DETECTED }?.packageName
                        ?: list.firstOrNull { it.kind == LinkTarget.Kind.GUESSED }?.packageName
                        ?: ""
                }
            }
            targetsLoading = false
        }
    }

    fun loadMeta(u: String) {
        metaLoading = true
        scope.launch {
            val meta = Links.fetchMeta(u)
            if (!nameEdited) {
                name = meta.title
                    ?: shared?.subject?.takeIf { it.isNotBlank() && it.length <= 60 }
                    ?: shared?.text?.replace(u, "")?.trim()?.trim(':', '-', '–', ' ')?.takeIf { it.length in 2..40 }
                    ?: Links.nameFromUri(u)
            }
            val img = meta.image
            if (img != null) {
                val p = runCatching {
                    val bytes = fetchBytes(img)
                    withContext(Dispatchers.IO) { Images.importBytes(ctx, bytes, "icons", 512) }
                }.getOrNull()
                if (p != null) {
                    thumbPath = p
                    if (existing == null && choice == IconChoice.DEFAULT) choice = IconChoice.THUMB
                }
            }
            val ic = meta.icon
            if (ic != null) {
                val p = runCatching {
                    val bytes = fetchBytes(ic)
                    withContext(Dispatchers.IO) { Images.importBytes(ctx, bytes, "icons", 512, minPx = 96) }
                }.getOrNull()
                if (p != null) {
                    favPath = p
                    if (existing == null && web && choice != IconChoice.SYMBOL && choice != IconChoice.CUSTOM) choice = IconChoice.FAVICON
                }
            }
            metaLoading = false
        }
    }

    fun analyze() {
        val u = Links.extract(linkText)
        if (u == null) {
            linkError = "Kein Link gefunden. Bitte einen Link einfügen (z. B. https://www.zdf.de/…)."
            return
        }
        linkError = null
        val changed = u != uri
        uri = u
        if (!web && (changed || targets.isEmpty())) loadTargets(u)
        if (changed) {
            if (!nameEdited) name = if (web) (Uri.parse(u).host?.removePrefix("www.") ?: Links.nameFromUri(u)) else Links.nameFromUri(u)
            loadMeta(u)
        }
        if (web) {
            targetPkg = Links.BROWSER
            step = 3
        } else step = 2
    }

    // Geteilter Link: sofort auslesen
    LaunchedEffect(Unit) {
        if (existing == null && shared != null) analyze()
        if (existing != null && existing.type == ItemType.LINK && !web) loadTargets(existing.uri)
    }

    fun buildItem(): HomeItem {
        val base = existing ?: HomeItem(type = ItemType.LINK, label = "")
        val mode = when (choice) {
            IconChoice.DEFAULT -> IconMode.DEFAULT
            IconChoice.SYMBOL -> IconMode.SYMBOL
            IconChoice.THUMB, IconChoice.CUSTOM, IconChoice.FAVICON -> IconMode.IMAGE
        }
        val img = when (choice) {
            IconChoice.THUMB -> thumbPath.orEmpty()
            IconChoice.FAVICON -> favPath.orEmpty()
            IconChoice.CUSTOM -> customPath
            else -> ""
        }
        return if (isApp) {
            base.copy(label = name.trim(), iconMode = mode, symbol = symbol, color = color, imagePath = img)
        } else {
            base.copy(
                type = ItemType.LINK, label = name.trim(), uri = uri, packageName = targetPkg,
                className = "", iconMode = mode, symbol = symbol, color = color, imagePath = img,
            )
        }
    }

    if (pickingApp) {
        BackHandler { pickingApp = false }
        AppPickerScreen(
            title = "Ziel-App wählen",
            onBack = { pickingApp = false },
            onPick = { app ->
                if (targets.none { it.packageName == app.packageName }) {
                    targets = listOf(LinkTarget(app.packageName, app.label, LinkTarget.Kind.CHOSEN)) + targets
                }
                targetPkg = app.packageName
                pickingApp = false
            },
        )
        return
    }

    /** Heruntergeladene/gewählte Bilder, die am Ende nicht verwendet werden, wieder löschen. */
    fun discardUnused(keep: String) {
        val original = existing?.imagePath.orEmpty()
        listOfNotNull(thumbPath, favPath, customPath.takeIf { it.isNotBlank() })
            .filter { it != keep && it != original }
            .forEach { Images.delete(it) }
    }

    val minStep = if (existing != null) 3 else 1
    fun goBack() {
        if (isApp || step <= minStep) {
            discardUnused(keep = "")
            onCancel()
        } else step = if (web && step == 3) 1 else step - 1
    }
    BackHandler { goBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            isApp -> "Symbol bearbeiten"
                            web && existing != null -> "Webseite bearbeiten"
                            web -> "Webseite anheften"
                            existing != null -> "Sprung-Symbol bearbeiten"
                            else -> "Neues Sprung-Symbol"
                        }
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { goBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück")
                    }
                },
            )
        }
    ) { pad ->
        Column(
            Modifier
                .padding(pad)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!isApp) StepIndicator(step, web)

            when (step) {
                1 -> {
                    Text(if (web) "1. Adresse" else "1. Link", style = MaterialTheme.typography.titleLarge)
                    if (web) Text(
                        "Adresse der Webseite eingeben (z. B. orf.at) – oder im Browser auf „Teilen“ tippen und " +
                            "„Als Symbol auf Vela“ wählen. Die Seite öffnet sich immer im Standardbrowser.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    ) else Text(
                        "Tipp: In der ZDF-App (oder jeder anderen App) bei einer Sendung auf „Teilen“ tippen und " +
                            "„Als Symbol auf Vela“ wählen – dann wird der Link automatisch übernommen. " +
                            "Oder hier einen Link bzw. Deeplink einfügen.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = linkText,
                        onValueChange = { linkText = it; linkError = null },
                        label = { Text(if (web) "Webadresse" else "Link oder geteilter Text") },
                        isError = linkError != null,
                        supportingText = { linkError?.let { Text(it) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(onClick = {
                        clipboard.getText()?.text?.let { linkText = it; linkError = null }
                    }) {
                        Icon(Icons.Filled.ContentPaste, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Aus Zwischenablage einfügen")
                    }
                    Button(onClick = { analyze() }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                        Text(if (web) "Weiter" else "Link auslesen", fontSize = 17.sp)
                    }
                }

                2 -> {
                    Text("2. Ziel-App", style = MaterialTheme.typography.titleLarge)
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Column(Modifier.fillMaxWidth().padding(12.dp)) {
                            Text("Erkannter Link", fontWeight = FontWeight.SemiBold)
                            Text(uri, maxLines = 3, overflow = TextOverflow.Ellipsis, fontSize = 14.sp)
                        }
                    }
                    if (targetsLoading) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(24.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Suche passende Apps …")
                        }
                    } else {
                        TargetRow("", "Automatisch (Android entscheidet)", null, targetPkg == "") { targetPkg = "" }
                        TargetRow(Links.defaultBrowser(ctx).orEmpty(), "Standardbrowser", "Webseite", targetPkg == Links.BROWSER) {
                            targetPkg = Links.BROWSER
                        }
                        targets.forEach { t ->
                            val tag = when (t.kind) {
                                LinkTarget.Kind.DETECTED -> "erkannt"
                                LinkTarget.Kind.GUESSED -> "vermutet"
                                LinkTarget.Kind.BROWSER -> "Browser"
                                LinkTarget.Kind.CHOSEN -> "ausgewählt"
                            }
                            TargetRow(t.packageName, t.label, tag, targetPkg == t.packageName) { targetPkg = t.packageName }
                        }
                        OutlinedButton(onClick = { pickingApp = true }, modifier = Modifier.fillMaxWidth()) {
                            Text("Andere App wählen …")
                        }
                        if (targets.none { it.kind == LinkTarget.Kind.DETECTED }) {
                            Text(
                                "Keine App hat sich direkt für diesen Link angemeldet. Mit „Ausprobieren“ prüfen, " +
                                    "ob die gewählte App die Sendung öffnet – sonst öffnet sich der Browser.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(onClick = {
                            if (!Links.open(ctx, uri, targetPkg)) {
                                Toast.makeText(ctx, "Konnte nicht geöffnet werden", Toast.LENGTH_SHORT).show()
                            }
                        }, modifier = Modifier.weight(1f).height(52.dp)) { Text("Ausprobieren") }
                        Button(onClick = { step = 3 }, modifier = Modifier.weight(1f).height(52.dp)) { Text("Weiter") }
                    }
                }

                else -> {
                    if (!isApp) Text(if (web) "2. Symbol & Name" else "3. Symbol & Name", style = MaterialTheme.typography.titleLarge)
                    val preview = buildItem()
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Surface(shape = RoundedCornerShape(24.dp), color = Color.White, shadowElevation = 3.dp) {
                            Column(
                                Modifier.width(180.dp).padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                ItemIcon(preview, 96.dp)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    name.ifBlank { "Name" }, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    color = Color(0xFF1A1A1A),
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it; nameEdited = true },
                        label = { Text("Name unter dem Symbol") },
                        singleLine = true,
                        trailingIcon = { if (metaLoading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text("Symbol", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FilterChip(selected = choice == IconChoice.DEFAULT, onClick = { choice = IconChoice.DEFAULT },
                            label = { Text(if (web) "Browser" else "Standard (App)") })
                        if (favPath != null) {
                            FilterChip(selected = choice == IconChoice.FAVICON, onClick = { choice = IconChoice.FAVICON },
                                label = { Text("Webseiten-Symbol") })
                        }
                        if (thumbPath != null) {
                            FilterChip(selected = choice == IconChoice.THUMB, onClick = { choice = IconChoice.THUMB },
                                label = { Text("Vorschaubild") })
                        }
                        FilterChip(selected = choice == IconChoice.SYMBOL, onClick = { choice = IconChoice.SYMBOL },
                            label = { Text("Symbol") })
                        FilterChip(selected = choice == IconChoice.CUSTOM, onClick = {
                            if (customPath.isBlank()) pickImage.launch("image/*") else choice = IconChoice.CUSTOM
                        }, label = { Text("Eigenes Bild") })
                    }

                    when (choice) {
                        IconChoice.SYMBOL -> {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Symbols.all.forEach { (key, _) ->
                                    val sel = key == symbol
                                    Box(
                                        Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(
                                                BorderStroke(if (sel) 3.dp else 0.dp, if (sel) MaterialTheme.colorScheme.primary else Color.Transparent),
                                                RoundedCornerShape(14.dp),
                                            )
                                            .clickable { symbol = key }
                                            .padding(4.dp)
                                    ) { SymbolIcon(key, Color(color), 48.dp) }
                                }
                            }
                            Text("Farbe", style = MaterialTheme.typography.titleMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Symbols.colors.forEach { c ->
                                    val sel = c == color
                                    Box(
                                        Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(Color(c))
                                            .border(BorderStroke(if (sel) 4.dp else 1.dp, if (sel) Color(0xFF111111) else Color.White), CircleShape)
                                            .clickable { color = c }
                                    )
                                }
                            }
                        }
                        IconChoice.CUSTOM -> {
                            OutlinedButton(onClick = { pickImage.launch("image/*") }) { Text("Anderes Bild wählen …") }
                        }
                        else -> {}
                    }

                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = {
                            val item = buildItem()
                            store.upsert(item)
                            discardUnused(keep = item.imagePath)
                            onDone()
                        },
                        enabled = name.isNotBlank() && (isApp || uri.isNotBlank()),
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) { Text("Speichern", fontSize = 18.sp) }
                    if (!isApp && existing != null) {
                        OutlinedButton(onClick = { step = 1 }, modifier = Modifier.fillMaxWidth()) { Text(if (web) "Adresse ändern" else "Link oder Ziel-App ändern") }
                    }
                }
            }
        }
    }
}

@Composable
private fun StepIndicator(step: Int, web: Boolean) {
    // Webseite: nur „Adresse“ (Schritt 1) und „Symbol“ (Schritt 3)
    val steps = if (web) listOf(1 to "Adresse", 3 to "Symbol") else listOf(1 to "Link", 2 to "Ziel-App", 3 to "Symbol")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        steps.forEachIndexed { i, (stepNo, label) ->
            val active = step == stepNo
            val done = step > stepNo
            Surface(
                shape = RoundedCornerShape(50),
                color = when {
                    active -> MaterialTheme.colorScheme.primary
                    done -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surfaceVariant
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    "${i + 1}. $label",
                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 8.dp),
                    fontSize = 14.sp,
                )
            }
        }
    }
}

@Composable
private fun TargetRow(pkg: String, label: String, tag: String?, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onSelect)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        if (pkg.isNotBlank()) {
            AppRowIcon(pkg, "", 36)
            Spacer(Modifier.width(12.dp))
        }
        Text(label, fontSize = 17.sp, modifier = Modifier.weight(1f))
        if (tag != null) {
            Text(tag, fontSize = 13.sp, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.SemiBold)
        }
    }
}
