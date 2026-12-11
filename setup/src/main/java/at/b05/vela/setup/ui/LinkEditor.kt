package at.b05.vela.setup.ui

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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WbSunny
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
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.b05.vela.setup.LinkTools
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID

/** Dieselben Symbole und Farben wie in Vela (Schlüssel müssen übereinstimmen). */
internal val VelaSymbols: List<Pair<String, ImageVector>> = listOf(
    "tv" to Icons.Filled.Tv, "movie" to Icons.Filled.Movie, "radio" to Icons.Filled.Radio,
    "music" to Icons.Filled.MusicNote, "news" to Icons.Filled.Newspaper, "phone" to Icons.Filled.Phone,
    "chat" to Icons.AutoMirrored.Filled.Chat, "mail" to Icons.Filled.Mail, "person" to Icons.Filled.Person,
    "family" to Icons.Filled.Groups, "photo" to Icons.Filled.Photo, "camera" to Icons.Filled.CameraAlt,
    "video" to Icons.Filled.Videocam, "weather" to Icons.Filled.WbSunny, "calendar" to Icons.Filled.Event,
    "book" to Icons.AutoMirrored.Filled.MenuBook, "food" to Icons.Filled.Restaurant, "shop" to Icons.Filled.ShoppingCart,
    "health" to Icons.Filled.MedicalServices, "sport" to Icons.Filled.SportsSoccer, "game" to Icons.Filled.SportsEsports,
    "garden" to Icons.Filled.LocalFlorist, "pets" to Icons.Filled.Pets, "coffee" to Icons.Filled.LocalCafe,
    "heart" to Icons.Filled.Favorite, "star" to Icons.Filled.Star, "home" to Icons.Filled.Home,
    "cake" to Icons.Filled.Cake, "web" to Icons.Filled.Language,
)
internal val VelaColors: List<Long> = listOf(
    0xFF1565C0, 0xFF283593, 0xFF00838F, 0xFF00796B, 0xFF2E7D32,
    0xFF6A1B9A, 0xFFEF6C00, 0xFF6D4C41, 0xFF546E7A, 0xFF263238,
)

internal fun symbolVector(key: String): ImageVector = VelaSymbols.firstOrNull { it.first == key }?.second ?: Icons.Filled.Star

@Composable
internal fun SymbolBox(key: String, color: Long, size: Dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size * 0.26f)).background(Color(color)),
        contentAlignment = Alignment.Center,
    ) { Icon(symbolVector(key), null, tint = Color.White, modifier = Modifier.size(size * 0.6f)) }
}

private const val BROWSER = "@browser"

/**
 * Sprung-Symbol oder Webseite für den Fernseher anlegen/bearbeiten – komplett am Handy.
 * Ziel-App wird aus den Apps am Fernseher gewählt (Vorschlag anhand der Domain).
 * Das Vorschaubild lädt Vela TV selbst aus dem Internet („imageUrl“).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun LinkEditor(
    existing: JSONObject?,
    initialText: String?,
    apps: List<TvApp>,
    onSave: (JSONObject) -> Unit,
    onCancel: () -> Unit,
) {
    BackHandler(onBack = onCancel)
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var linkText by remember { mutableStateOf(existing?.optString("uri") ?: initialText.orEmpty()) }
    var uri by remember { mutableStateOf(existing?.optString("uri").orEmpty()) }
    var target by remember { mutableStateOf(existing?.optString("pkg").orEmpty()) }
    var name by remember { mutableStateOf(existing?.optString("label").orEmpty()) }
    var nameEdited by remember { mutableStateOf(existing != null) }
    var iconMode by remember { mutableStateOf(existing?.optString("iconMode")?.ifBlank { null } ?: "DEFAULT") }
    var symbol by remember { mutableStateOf(existing?.optString("symbol")?.ifBlank { null } ?: "tv") }
    var color by remember { mutableLongStateOf(existing?.optLong("color", VelaColors.first()) ?: VelaColors.first()) }
    var imageUrl by remember { mutableStateOf(existing?.optString("imageUrl")?.ifBlank { null }) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showAllApps by remember { mutableStateOf(false) }
    // Bild, das schon am Fernseher liegt (z. B. dort gewähltes eigenes Bild)
    val tvHasImage = existing?.optString("image")?.isNotBlank() == true

    fun analyze() {
        val u = LinkTools.extract(linkText)
        if (u == null) {
            error = "Kein Link gefunden"
            return
        }
        error = null
        uri = u
        // Ziel-App vorschlagen: passt der Domain-Name zu einer App am Fernseher?
        if (existing == null || target.isBlank()) {
            val words = LinkTools.hostWords(u)
            target = apps.firstOrNull { a -> words.any { w -> a.pkg.lowercase().contains(w) || a.label.lowercase().contains(w) } }?.pkg
                ?: if (u.startsWith("http", true)) BROWSER else ""
        }
        if (!nameEdited) name = LinkTools.nameFromUri(u)
        loading = true
        scope.launch {
            val info = withContext(Dispatchers.IO) { LinkTools.fetchInfo(u) }
            if (!nameEdited && info.title != null) name = info.title
            imageUrl = info.image
            if (existing == null && info.image != null && iconMode == "DEFAULT") iconMode = "IMAGE"
            loading = false
        }
    }

    LaunchedEffect(Unit) { if (existing == null && !initialText.isNullOrBlank()) analyze() }

    val words = remember(uri) { LinkTools.hostWords(uri) }
    val suggested = apps.filter { a -> words.any { w -> a.pkg.lowercase().contains(w) || a.label.lowercase().contains(w) } }
    val targetApp = apps.firstOrNull { it.pkg == target }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existing != null) "Sprung-Symbol bearbeiten" else "Sprung-Symbol / Webseite") },
                navigationIcon = { IconButton(onClick = onCancel) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") } },
            )
        },
        bottomBar = {
            Button(
                onClick = {
                    val o = JSONObject(existing?.toString() ?: "{}")
                        .put("id", existing?.optString("id")?.ifBlank { null } ?: UUID.randomUUID().toString())
                        .put("type", "LINK")
                        .put("label", name.trim())
                        .put("pkg", target)
                        .put("cls", "")
                        .put("uri", uri)
                        .put("iconMode", iconMode)
                        .put("symbol", symbol)
                        .put("color", color)
                    if (iconMode == "IMAGE") {
                        // neues Vorschaubild -> Vela TV lädt es; bisheriges Bild am TV verwerfen
                        if (imageUrl != null && imageUrl != existing?.optString("imageUrl")) o.put("image", "")
                        o.put("imageUrl", imageUrl ?: "")
                    } else {
                        o.put("image", "").put("imageUrl", "")
                    }
                    onSave(o)
                },
                enabled = uri.isNotBlank() && name.isNotBlank() && !(iconMode == "IMAGE" && imageUrl == null && !tvHasImage),
                modifier = Modifier.fillMaxWidth().padding(16.dp).height(52.dp),
            ) { Text("Übernehmen", fontSize = 17.sp) }
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Tipp: In der ZDF-App (oder jeder anderen App bzw. im Browser) am Handy „Teilen“ → „Vela Setup“ – " +
                    "der Link landet direkt hier. Danach mit „Auf Fernseher übertragen“ speichern.",
                fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = linkText, onValueChange = { linkText = it; error = null },
                label = { Text("Link, Deeplink oder Webadresse") },
                isError = error != null, supportingText = { error?.let { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { clipboard.getText()?.text?.let { linkText = it; analyze() } }) {
                    Icon(Icons.Filled.ContentPaste, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Einfügen")
                }
                Button(onClick = { analyze() }) { Text("Link auslesen") }
                if (loading) CircularProgressIndicator(Modifier.size(28.dp).align(Alignment.CenterVertically))
            }

            if (uri.isNotBlank()) {
                Text("Öffnen mit (am Fernseher)", style = MaterialTheme.typography.titleMedium)
                TargetChoice(null, "Standardbrowser (Webseite)", target == BROWSER) { target = BROWSER }
                TargetChoice(null, "Automatisch (Android entscheidet)", target == "") { target = "" }
                (suggested + listOfNotNull(targetApp)).distinctBy { it.pkg }.forEach { a ->
                    TargetChoice(a.icon, a.label + if (a in suggested) "  · vorgeschlagen" else "", target == a.pkg) { target = a.pkg }
                }
                OutlinedButton(onClick = { showAllApps = !showAllApps }) { Text(if (showAllApps) "Weniger Apps" else "Andere App am Fernseher …") }
                if (showAllApps) {
                    apps.forEach { a -> TargetChoice(a.icon, a.label, target == a.pkg) { target = a.pkg; showAllApps = false } }
                }

                OutlinedTextField(
                    value = name, onValueChange = { name = it; nameEdited = true },
                    label = { Text("Name unter dem Symbol") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                )

                Text("Symbol", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = iconMode == "DEFAULT", onClick = { iconMode = "DEFAULT" }, label = { Text("App-Symbol") })
                    if (imageUrl != null || tvHasImage) FilterChip(selected = iconMode == "IMAGE", onClick = { iconMode = "IMAGE" }, label = { Text("Vorschaubild") })
                    FilterChip(selected = iconMode == "SYMBOL", onClick = { iconMode = "SYMBOL" }, label = { Text("Symbol") })
                }
                when (iconMode) {
                    "SYMBOL" -> {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            VelaSymbols.forEach { (key, _) ->
                                val sel = key == symbol
                                Box(
                                    Modifier.clip(RoundedCornerShape(12.dp))
                                        .border(BorderStroke(if (sel) 3.dp else 0.dp, if (sel) MaterialTheme.colorScheme.primary else Color.Transparent), RoundedCornerShape(12.dp))
                                        .clickable { symbol = key }.padding(3.dp)
                                ) { SymbolBox(key, color, 44.dp) }
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            VelaColors.forEach { c ->
                                val sel = c == color
                                Box(
                                    Modifier.size(40.dp).clip(CircleShape).background(Color(c))
                                        .border(BorderStroke(if (sel) 4.dp else 1.dp, if (sel) Color(0xFF111111) else Color.White), CircleShape)
                                        .clickable { color = c }
                                )
                            }
                        }
                    }
                    "IMAGE" -> Text(
                        "Vela TV lädt das Vorschaubild der Seite selbst herunter.",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    else -> Text(
                        if (targetApp != null) "Zeigt das Symbol von „${targetApp.label}“." else "Zeigt das Symbol der App, die den Link öffnet.",
                        fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun TargetChoice(icon: ImageBitmap?, label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick)
        if (icon != null) {
            Image(icon, null, Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)))
            Spacer(Modifier.width(10.dp))
        }
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}
