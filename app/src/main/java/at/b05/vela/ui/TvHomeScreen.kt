package at.b05.vela.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Input
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import at.b05.vela.HomeOverrideService
import at.b05.vela.update.AutoUpdate
import at.b05.vela.data.Apps
import at.b05.vela.data.HomeItem
import at.b05.vela.data.IconMode
import at.b05.vela.data.Images
import at.b05.vela.data.ItemType
import at.b05.vela.data.Look
import at.b05.vela.data.NetState
import at.b05.vela.data.Store
import at.b05.vela.data.TvInput
import at.b05.vela.data.TvSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val White60 = Color.White.copy(alpha = 0.6f)

/** Ob Texte auf dem Hintergrund hell dargestellt werden müssen. */
fun Look.isDarkBackground(): Boolean = when (bgMode) {
    "image", "system" -> true
    else -> androidx.compose.ui.graphics.Color(bgColor).luminance() < 0.45f
}

/**
 * Vela TV im Apple-TV-Stil:
 * Statusleiste (Begrüßung, Uhr, Datum, Eingänge/Netzwerk/Einstellungen), farbiges Leuchten passend zur gewählten App,
 * großer App-Name und Kachelreihen, deren aktive Reihe in einer Glasfläche liegt.
 * Langes Drücken von OK auf einer Kachel startet das Verschieben.
 */
@Composable
fun TvHomeScreen(
    store: Store,
    refreshKey: Int,
    homeKey: Int = 0,
    onOpenSettings: () -> Unit,
    onLaunch: (HomeItem) -> Unit,
) {
    val ctx = LocalContext.current
    val look = store.look
    val items = remember(store.items, refreshKey) { store.items.filter { Apps.isAvailable(ctx, it) } }
    val cols = look.columns.coerceIn(3, 6)
    val rows = remember(items, cols) { items.chunked(cols) }

    var focusedId by remember { mutableStateOf<String?>(null) }
    var movingId by remember { mutableStateOf<String?>(null) }
    val focused = items.firstOrNull { it.id == focusedId }
    val requesters = remember { HashMap<String, FocusRequester>() }
    fun requester(id: String) = requesters.getOrPut(id) { FocusRequester() }
    val listState = rememberLazyListState()

    // Beim Start / nach Rückkehr: zuletzt gewählte bzw. erste Kachel fokussieren
    LaunchedEffect(refreshKey, items.firstOrNull()?.id) {
        if (items.isNotEmpty() && movingId == null) {
            delay(150)
            val id = focusedId?.takeIf { f -> items.any { it.id == f } } ?: items.first().id
            runCatching { requester(id).requestFocus() }
        }
    }
    // Home-Taste: ganz nach oben zur ersten App (wie bei Apple TV)
    LaunchedEffect(homeKey) {
        if (homeKey == 0 || items.isEmpty()) return@LaunchedEffect
        movingId = null
        delay(220) // nach dem Fokus-Wiederherstellen von onResume
        runCatching { listState.animateScrollToItem(0) }
        focusedId = items.first().id
        runCatching { requester(items.first().id).requestFocus() }
    }
    // Beim Verschieben folgt der Fokus der Kachel (auch über Reihen hinweg)
    LaunchedEffect(store.items, movingId) {
        val id = movingId ?: return@LaunchedEffect
        val row = rows.indexOfFirst { r -> r.any { it.id == id } }
        if (row >= 0) runCatching { listState.animateScrollToItem(row) }
        delay(30)
        runCatching { requester(id).requestFocus() }
    }

    fun move(id: String, delta: Int) {
        val i = items.indexOfFirst { it.id == id }
        if (i < 0) return
        val j = (i + delta).coerceIn(0, items.lastIndex)
        if (i == j) return
        store.moveTo(id, items[j].id)
    }

    val accent = focused?.let { rememberAccent(it) } ?: Color(0xFF3A4A63)


    Box(Modifier.fillMaxSize()) {
        TvBackground(look, accent)
        Column(Modifier.fillMaxSize()) {
            StatusBar(look, onOpenSettings)

            Spacer(Modifier.weight(0.9f))

            if (items.isEmpty()) {
                Text(
                    "Noch keine Apps – oben rechts „Einstellungen“ lange drücken oder mit „Vela Setup“ am Handy einrichten.",
                    color = White60, fontSize = 20.sp, modifier = Modifier.padding(start = 52.dp, bottom = 120.dp),
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxWidth().weight(2.2f),
                    contentPadding = PaddingValues(start = 36.dp, end = 36.dp, top = 6.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(rows, key = { i, _ -> "row$i" }) { rowIndex, row ->
                        // Dock: nur die erste Reihe liegt in einer Glasfläche; ist sie aktiv, leuchtet sie etwas heller
                        val dock = rowIndex == 0
                        val active = row.any { it.id == focusedId }
                        val bg by animateColorAsState(
                            when {
                                !dock -> Color.Transparent
                                active -> Color.White.copy(alpha = 0.10f)
                                else -> Color.White.copy(alpha = 0.06f)
                            }, tween(250), label = "row",
                        )
                        val border by animateColorAsState(
                            if (dock) Color.White.copy(alpha = if (active) 0.16f else 0.09f) else Color.Transparent,
                            tween(250), label = "rowBorder",
                        )
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(bg)
                                .border(BorderStroke(1.dp, border), RoundedCornerShape(24.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            row.forEach { item ->
                                key(item.id) {
                                    TvTile(
                                        item = item,
                                        look = look,
                                        moving = movingId == item.id,
                                        modifier = Modifier.weight(1f),
                                        focusRequester = requester(item.id),
                                        onFocused = { focusedId = item.id },
                                        onClick = { onLaunch(item) },
                                        onStartMove = { movingId = item.id },
                                        onMove = { d -> move(item.id, d) },
                                        onMoveRows = { r -> move(item.id, r * cols) },
                                        onStopMove = { movingId = null },
                                    )
                                }
                            }
                            // leere Plätze in der letzten Reihe auffüllen
                            repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        if (movingId != null) {
            Text(
                "◀ ▲ ▼ ▶  verschieben      OK  ablegen",
                color = Color.White.copy(alpha = 0.9f), fontSize = 18.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 22.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun TvBackground(look: Look, accent: Color) {
    val glow = animateColorAsState(accent, tween(500), label = "glow")
    when (look.bgMode) {
        "system" -> Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f + look.bgDim)))
        "image" -> {
            val bmp = remember(look.bgImage) { Images.load(look.bgImage) }
            Box(Modifier.fillMaxSize().background(Color(0xFF0B0C10)))
            if (bmp != null) Image(bmp, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.30f + look.bgDim)))
        }
        else -> Box(Modifier.fillMaxSize().background(lerp(Color(look.bgColor), Color.Black, 0.35f)))
    }
    // Farbiges Leuchten der gewählten App
    Box(
        Modifier.fillMaxSize().drawBehind {
            drawRect(
                Brush.radialGradient(
                    colors = listOf(lerp(glow.value, Color.Black, 0.35f).copy(alpha = 0.85f), Color.Transparent),
                    center = Offset(size.width * 0.27f, size.height * 0.33f),
                    radius = size.maxDimension * 0.6f,
                )
            )
        }
    )
    // Abdunkeln nach rechts unten für Ruhe und Lesbarkeit
    Box(
        Modifier.fillMaxSize().background(
            Brush.linearGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                start = Offset(0f, 0f), end = Offset(2400f, 1400f),
            )
        )
    )
}

// ---------------------------------------------------------------------------------------------
// Statusleiste
// ---------------------------------------------------------------------------------------------

@Composable
private fun StatusBar(look: Look, onOpenVela: () -> Unit) {
    val ctx = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000L - now % 1000L)
        }
    }
    val net by produceState(TvSystem.network(ctx), now / 10_000) { value = TvSystem.network(ctx) }
    val inputs = remember { TvSystem.inputs(ctx) }
    var showInputs by remember { mutableStateOf(false) }
    var showSleep by remember { mutableStateOf(false) }
    var adblock by remember { mutableStateOf(TvSystem.adblockOn(ctx)) }
    LaunchedEffect(now / 30_000) { adblock = TvSystem.adblockOn(ctx) }
    val sleepAt = remember(now / 1000) { HomeOverrideService.sleepAt(ctx) }
    val sleepLeft = (sleepAt - now).coerceAtLeast(0)
    val sleepTotal = HomeOverrideService.sleepTotal(ctx) * 60_000L
    val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)

    Row(
        Modifier.fillMaxWidth().padding(start = 52.dp, end = 40.dp, top = 22.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                TvSystem.greeting(hour),
                style = TextStyle(fontSize = 12.sp, color = White60, letterSpacing = 2.4.sp, fontWeight = FontWeight.Medium),
                maxLines = 1,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (look.showClock) {
                    Text(
                        SimpleDateFormat("HH:mm", Locale.GERMAN).format(Date(now)),
                        style = TextStyle(fontSize = 46.sp, fontWeight = FontWeight.Light, color = Color.White, letterSpacing = (-0.5).sp),
                        maxLines = 1, softWrap = false,
                    )
                }
                if (look.showClock && look.showDate) {
                    Spacer(Modifier.width(16.dp))
                    Box(Modifier.width(1.dp).height(26.dp).background(Color.White.copy(alpha = 0.25f)))
                    Spacer(Modifier.width(16.dp))
                }
                if (look.showDate) {
                    Text(
                        SimpleDateFormat("EEEE  d. MMMM", Locale.GERMAN).format(Date(now)).uppercase(Locale.GERMAN),
                        style = TextStyle(fontSize = 13.sp, color = White60, letterSpacing = 1.8.sp, fontWeight = FontWeight.Medium),
                        maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        // Rechts: runde Symbol-Schaltflächen, die beim Auswählen ihren Namen zeigen (wie tvOS)
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(top = 10.dp),
        ) {
            if (sleepLeft > 0) SleepRing(sleepLeft, sleepTotal)
            AutoUpdate.pendingConfirm?.let { confirm ->
                Pill(Icons.Filled.SystemUpdate, "Update installieren") {
                    runCatching { ctx.startActivity(confirm) }
                    AutoUpdate.pendingConfirm = null
                }
            }
            // Reihenfolge und Sichtbarkeit wählbar (Vela-Einstellungen oder Vela Setup)
            look.barItems().forEach { key ->
                when (key) {
                    "inputs" -> if (inputs.isNotEmpty()) {
                        Pill(Icons.Filled.Input, "Eingänge") {
                            if (inputs.size == 1) TvSystem.openInput(ctx, inputs.first()) else showInputs = true
                        }
                    }
                    "network" -> Pill(
                        when (net) {
                            NetState.ETHERNET -> Icons.Filled.Cable
                            NetState.WIFI -> Icons.Filled.Wifi
                            NetState.OFFLINE -> Icons.Filled.WifiOff
                        },
                        when (net) {
                            NetState.ETHERNET -> "Ethernet"
                            NetState.WIFI -> "WLAN"
                            NetState.OFFLINE -> "Offline"
                        },
                    ) { TvSystem.openNetworkSettings(ctx) }
                    "adblock" -> Pill(
                        if (adblock) Icons.Filled.Shield else Icons.Outlined.Shield,
                        if (adblock) "Werbeblocker an" else "Werbeblocker aus",
                        active = adblock,
                    ) {
                        val on = !adblock
                        if (TvSystem.setAdblock(ctx, on)) {
                            adblock = TvSystem.adblockOn(ctx)
                            Toast.makeText(
                                ctx,
                                if (on) "Werbeblocker an (AdGuard DNS)" else "Werbeblocker aus",
                                Toast.LENGTH_SHORT,
                            ).show()
                        } else {
                            Toast.makeText(ctx, "Werbeblocker braucht eine Freigabe: in Vela Setup Schritt 3 erneut ausführen", Toast.LENGTH_LONG).show()
                        }
                    }
                    "sleep" -> Pill(Icons.Filled.Bedtime, "Schlaf-Timer") { showSleep = true }
                    // Klick: Android-Einstellungen · lang drücken: Vela-Einstellungen
                    "settings" -> Pill(
                        Icons.Filled.Settings, "Einstellungen",
                        onLongClick = onOpenVela,
                    ) { TvSystem.openSystemSettings(ctx) }
                }
            }
        }
    }

    if (showSleep) {
        SleepDialog(active = sleepLeft > 0, onDismiss = { showSleep = false }) { minutes ->
            showSleep = false
            val ok = HomeOverrideService.setSleepTimer(ctx, minutes)
            val msg = when {
                !ok -> "Schlaf-Timer braucht den Home-Tasten-Dienst (Vela Setup, Schritt 3)"
                minutes == 0 -> "Schlaf-Timer aus"
                minutes % 60 == 0 -> "Der Fernseher schaltet sich in ${minutes / 60} Stunde${if (minutes > 60) "n" else ""} aus"
                else -> "Der Fernseher schaltet sich in $minutes Minuten aus"
            }
            Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
        }
    }

    if (showInputs) {
        InputsDialog(inputs, onDismiss = { showInputs = false }) { input ->
            showInputs = false
            if (!TvSystem.openInput(ctx, input)) Toast.makeText(ctx, "Eingang konnte nicht geöffnet werden", Toast.LENGTH_SHORT).show()
        }
    }
}

/** Kleiner Ring mit Restzeit des Schlaf-Timers – schließt sich, je näher das Ausschalten kommt. */
@Composable
private fun SleepRing(leftMs: Long, totalMs: Long) {
    val fraction = if (totalMs > 0) (leftMs.toFloat() / totalMs).coerceIn(0f, 1f) else 1f
    val anim by animateFloatAsState(fraction, tween(600), label = "sleepRing")
    val minutes = ((leftMs + 59_999) / 60_000).toInt()
    // Restzeit genau anzeigen: „45 min“ bzw. ab einer Stunde „1h 29m“ (zweizeilig, passt in den Ring)
    val top = if (minutes >= 60) "${minutes / 60}h" else "$minutes"
    val bottom = if (minutes >= 60) "${minutes % 60}m" else "min"
    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = { anim },
            modifier = Modifier.fillMaxSize(),
            color = Color.White,
            strokeWidth = 3.dp,
            trackColor = Color.White.copy(alpha = 0.15f),
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(top, color = Color.White, fontSize = 13.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            Text(bottom, color = Color.White.copy(alpha = 0.8f), fontSize = 10.sp, lineHeight = 10.sp, maxLines = 1, softWrap = false)
        }
    }
}

/** Runde Schaltfläche der Statusleiste: nur Symbol, beim Auswählen hell mit Namen (wie tvOS). */
@Composable
private fun Pill(
    icon: ImageVector,
    label: String?,
    modifier: Modifier = Modifier,
    alwaysLabel: Boolean = false,
    active: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, tween(160), label = "pill")
    val bg by animateColorAsState(
        when {
            focused -> Color.White
            active -> Color(0xFF2E7D5B).copy(alpha = 0.55f)
            else -> Color.White.copy(alpha = 0.10f)
        },
        tween(160), label = "pillBg",
    )
    val fg = if (focused) Color(0xFF111111) else Color.White
    val showLabel = label != null && (focused || alwaysLabel)

    // Langer Druck auf OK (nur wenn onLongClick gesetzt)
    val press = remember { arrayOfNulls<Job>(1) }
    var longFired by remember { mutableStateOf(false) }
    val keyModifier = if (onLongClick == null) Modifier else Modifier.onPreviewKeyEvent { e ->
        if (!isOk(e)) return@onPreviewKeyEvent false
        if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) {
            longFired = false
            press[0]?.cancel()
            press[0] = scope.launch {
                delay(700)
                longFired = true
                onLongClick()
            }
        }
        if (e.type == KeyEventType.KeyUp) {
            press[0]?.cancel()
            if (!longFired) onClick()
        }
        true
    }

    Surface(
        onClick = onClick,
        modifier = modifier.then(keyModifier).scale(scale).height(44.dp),
        shape = RoundedCornerShape(50),
        color = bg,
        border = BorderStroke(1.dp, Color.White.copy(alpha = if (focused) 0f else 0.14f)),
        interactionSource = interaction,
    ) {
        Row(
            Modifier.animateContentSize().padding(horizontal = if (showLabel) 16.dp else 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(22.dp))
            if (showLabel) {
                Spacer(Modifier.width(8.dp))
                Text(label.orEmpty(), color = fg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** Schlaf-Timer: 30 / 60 / 90 Minuten / 2 Stunden. */
@Composable
private fun SleepDialog(active: Boolean, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val first = remember { FocusRequester() }
        Column(
            Modifier
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF1C1E24))
                .padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Schlaf-Timer", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            Text("Der Fernseher schaltet sich danach automatisch aus.", color = White60, fontSize = 16.sp, softWrap = false)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(30 to "30 min", 60 to "60 min", 90 to "90 min", 120 to "2 Std.").forEachIndexed { i, (m, label) ->
                    Pill(
                        Icons.Filled.Bedtime, label,
                        modifier = if (i == 0) Modifier.focusRequester(first) else Modifier,
                        alwaysLabel = true,
                    ) { onPick(m) }
                }
            }
            if (active) Pill(Icons.Filled.Close, "Timer ausschalten", alwaysLabel = true) { onPick(0) }
        }
        LaunchedEffect(Unit) {
            delay(100)
            runCatching { first.requestFocus() }
        }
    }
}

@Composable
private fun InputsDialog(inputs: List<TvInput>, onDismiss: () -> Unit, onPick: (TvInput) -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        val first = remember { FocusRequester() }
        Column(
            Modifier
                .clip(RoundedCornerShape(28.dp))
                .background(Color(0xFF1C1E24))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Eingang wählen", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
            inputs.forEachIndexed { i, input ->
                Pill(
                    Icons.Filled.Input, input.label,
                    modifier = if (i == 0) Modifier.focusRequester(first) else Modifier,
                    alwaysLabel = true,
                ) { onPick(input) }
            }
        }
        LaunchedEffect(Unit) {
            delay(100)
            runCatching { first.requestFocus() }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Kacheln
// ---------------------------------------------------------------------------------------------

private val TileShape = RoundedCornerShape(18.dp)

/** Wackel-Winkel fürs Verschieben (nur aufgerufen, solange verschoben wird). */
@Composable
private fun wiggleAngle(): androidx.compose.runtime.State<Float> {
    val t = rememberInfiniteTransition(label = "wiggle")
    return t.animateFloat(-1.6f, 1.6f, infiniteRepeatable(tween(130), RepeatMode.Reverse), label = "angle")
}

private fun isOk(e: KeyEvent) = e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter

@Composable
private fun TvTile(
    item: HomeItem,
    look: Look,
    moving: Boolean,
    modifier: Modifier,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    onClick: () -> Unit,
    onStartMove: () -> Unit,
    onMove: (Int) -> Unit,
    onMoveRows: (Int) -> Unit,
    onStopMove: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val interaction = remember { MutableInteractionSource() }
    val isFocused by interaction.collectIsFocusedAsState()
    // Animationen als State – gelesen erst beim Zeichnen (graphicsLayer), damit nichts neu aufgebaut wird
    val scale = animateFloatAsState(
        if (isFocused || moving) 1.12f else 1f,
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
        label = "lift",
    )
    val elevation = animateDpAsState(if (isFocused) 30.dp else 2.dp, tween(260), label = "shadow")
    val lift = animateDpAsState(if (isFocused) (-4).dp else 0.dp, spring(dampingRatio = 0.6f), label = "liftY")
    val shine = remember { Animatable(-1f) }
    LaunchedEffect(isFocused) {
        if (isFocused) {
            shine.snapTo(-0.6f)
            shine.animateTo(1.6f, tween(900, easing = FastOutSlowInEasing))
        }
    }
    val accent = rememberAccent(item) ?: Color(0xFF4A5568)

    // Wackeln beim Verschieben – läuft nur auf der Kachel, die gerade verschoben wird
    val angle = if (moving) wiggleAngle() else null

    // Langes OK: nach 650 ms Verschiebemodus, sonst normaler Klick beim Loslassen
    val press = remember { arrayOfNulls<Job>(1) }
    var longFired by remember { mutableStateOf(false) }

    val banner by produceState<ImageBitmap?>(null, item.id, item.iconMode) {
        value = if (item.iconMode == IconMode.DEFAULT && item.type == ItemType.APP) {
            withContext(Dispatchers.IO) { Apps.banner(ctx, item.packageName, item.className) }
        } else null
    }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .focusRequester(focusRequester)
                .onFocusChanged { if (it.isFocused) onFocused() }
                .onPreviewKeyEvent { e ->
                    if (moving) {
                        if (e.type == KeyEventType.KeyDown) {
                            when (e.key) {
                                Key.DirectionLeft -> onMove(-1)
                                Key.DirectionRight -> onMove(1)
                                Key.DirectionUp -> onMoveRows(-1)
                                Key.DirectionDown -> onMoveRows(1)
                                else -> {}
                            }
                        }
                        // Das Loslassen direkt nach dem langen Drücken legt noch nicht ab
                        if (e.type == KeyEventType.KeyUp && (isOk(e) || e.key == Key.Back)) {
                            if (longFired && isOk(e)) longFired = false else onStopMove()
                        }
                        return@onPreviewKeyEvent true
                    }
                    if (!isOk(e)) return@onPreviewKeyEvent false
                    if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) {
                        longFired = false
                        press[0]?.cancel()
                        press[0] = scope.launch {
                            delay(650)
                            longFired = true
                            onStartMove()
                        }
                    }
                    if (e.type == KeyEventType.KeyUp) {
                        press[0]?.cancel()
                        if (!longFired) onClick()
                    }
                    true
                }
                .graphicsLayer {
                    translationY = lift.value.toPx()
                    scaleX = scale.value
                    scaleY = scale.value
                    rotationZ = angle?.value ?: 0f
                    shadowElevation = elevation.value.toPx()
                    shape = TileShape
                    clip = false
                }
                .clip(TileShape)
                .border(
                    BorderStroke(
                        if (isFocused || moving) 2.dp else 0.dp,
                        if (moving) Color(0xFFFFC857) else Color.White.copy(alpha = 0.9f),
                    ),
                    RoundedCornerShape(18.dp),
                )
                .focusable(interactionSource = interaction),
        ) {
            val b = banner
            if (b != null) {
                Image(b, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                val bg = when (look.tileStyle) {
                    "light" -> Brush.verticalGradient(listOf(Color(0xFFF7F8FA), Color(0xFFE2E6EB)))
                    "glass" -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.08f)))
                    else -> Brush.linearGradient(listOf(lerp(accent, Color.White, 0.16f), lerp(accent, Color.Black, 0.28f)))
                }
                Box(Modifier.fillMaxSize().background(bg), contentAlignment = Alignment.Center) {
                    ItemIcon(item, 60.dp * look.iconScale)
                }
            }
            // Glanzlicht: weicher Schimmer oben links + ein Lichtstreifen, der beim Auswählen einmal darüberläuft
            if (isFocused) {
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.linearGradient(0f to Color.White.copy(alpha = 0.16f), 0.5f to Color.Transparent)
                    )
                )
                Box(
                    Modifier.fillMaxSize().drawWithContent {
                        drawContent()
                        val x = size.width * shine.value
                        drawRect(
                            Brush.linearGradient(
                                colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.28f), Color.Transparent),
                                start = Offset(x - size.width * 0.35f, 0f),
                                end = Offset(x + size.width * 0.05f, size.height),
                            )
                        )
                    }
                )
            }
        }
        if (look.showLabels) {
            Spacer(Modifier.height(if (isFocused) 14.dp else 8.dp))
            Text(
                item.label,
                style = TextStyle(
                    fontSize = (17f * look.textScale).sp,
                    fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Normal,
                    color = Color.White.copy(alpha = if (isFocused) 1f else 0.6f),
                    shadow = Shadow(Color.Black.copy(alpha = 0.5f), blurRadius = 6f),
                ),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
