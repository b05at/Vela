package at.b05.vela.ui

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.b05.vela.ScreenLockService
import at.b05.vela.data.Apps
import at.b05.vela.data.HomeItem
import at.b05.vela.data.Images
import at.b05.vela.data.Look
import at.b05.vela.data.Store
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Ob Texte auf dem Hintergrund hell dargestellt werden müssen. */
fun Look.isDarkBackground(): Boolean = when (bgMode) {
    "image", "system" -> true
    else -> Color(bgColor).luminance() < 0.45f
}

private val TextDark = Color(0xFF1A1A1A)

/**
 * Startbildschirm für Handy und Tablet (Vela TV hat einen eigenen: [TvHomeScreen]).
 * Große Kacheln, Uhr oben, optional Dock und App-Übersicht.
 */
@Composable
fun HomeScreen(
    store: Store,
    refreshKey: Int,
    onOpenSettings: () -> Unit,
    onLaunch: (HomeItem) -> Unit,
) {
    val ctx = LocalContext.current
    val look = store.look
    val items = remember(store.items, refreshKey) { store.items.filter { Apps.isAvailable(ctx, it) } }

    // Dock unten (Favoriten) und optionale App-Übersicht
    val dockItems = if (look.dockEnabled) items.filter { it.dock }.take(5) else emptyList()
    val gridItems = if (look.dockEnabled) items.filterNot { it.dock } else items
    val showDock = look.dockEnabled && (dockItems.isNotEmpty() || look.drawerEnabled || look.settingsVia == "dock")
    val settingsOnDock = showDock && look.settingsVia == "dock"
    var drawerOpen by remember { mutableStateOf(false) }

    Box(
        Modifier
            .fillMaxSize()
            .then(
                // Doppeltipp auf eine freie Stelle: Bildschirm aus (Kacheln fangen ihre Tipps selbst ab)
                if (look.doubleTapLock) Modifier.pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = {
                        if (!ScreenLockService.lockScreen()) {
                            Toast.makeText(ctx, "Bitte in den Vela-Einstellungen „Bildschirm aus per Doppeltipp“ einrichten", Toast.LENGTH_LONG).show()
                        }
                    })
                } else Modifier
            )
            .then(
                // Nach oben wischen öffnet die App-Übersicht
                if (look.drawerEnabled) Modifier.pointerInput(Unit) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onVerticalDrag = { _, dy -> total += dy },
                        onDragEnd = { if (total < -120f) drawerOpen = true },
                    )
                } else Modifier
            )
    ) {
        HomeBackground(look)
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Header(look, onOpenSettings, holdEnabled = !settingsOnDock)
            if (items.isEmpty()) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "Noch keine Symbole ausgewählt.",
                        fontSize = 24.sp,
                        textAlign = TextAlign.Center,
                        color = if (look.isDarkBackground()) Color.White else TextDark,
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(onClick = onOpenSettings, modifier = Modifier.heightIn(min = 64.dp)) {
                        Text("Einrichten", fontSize = 22.sp)
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(look.columns),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = if (showDock) 12.dp else 32.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(gridItems, key = { it.id }) { item ->
                        HomeTile(item, look) { onLaunch(item) }
                    }
                }
            }
            if (showDock) {
                Dock(
                    items = dockItems,
                    look = look,
                    showDrawerButton = look.drawerEnabled,
                    holdForSettings = settingsOnDock,
                    onLaunch = onLaunch,
                    onOpenDrawer = { drawerOpen = true },
                    onOpenSettings = onOpenSettings,
                )
            } else if (look.drawerEnabled) {
                // ohne Dock: kleiner Knopf unten für alle Apps
                Box(Modifier.fillMaxWidth().padding(bottom = 12.dp), contentAlignment = Alignment.Center) {
                    DrawerButton(look) { drawerOpen = true }
                }
            }
        }

        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInVertically(tween(280)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(180)),
        ) {
            AppDrawer(store, look, onClose = { drawerOpen = false }) { app ->
                drawerOpen = false
                if (!Apps.launchApp(ctx, app.packageName, app.className)) {
                    Toast.makeText(ctx, "„${app.label}“ konnte nicht geöffnet werden", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}

@Composable
private fun HomeBackground(look: Look) {
    when (look.bgMode) {
        // Systemhintergrund scheint durch das transparente Fenster (FLAG_SHOW_WALLPAPER)
        "system" -> if (look.bgDim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = look.bgDim)))
        "image" -> {
            val bmp = remember(look.bgImage) { Images.load(look.bgImage) }
            Box(Modifier.fillMaxSize().background(Color(look.bgColor)))
            if (bmp != null) {
                Image(bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                if (look.bgDim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = look.bgDim)))
            }
        }
        else -> Box(Modifier.fillMaxSize().background(Color(look.bgColor)))
    }
}

/**
 * Kopfzeile mit Uhr und Datum. Versteckter Zugang zu den Einstellungen:
 * 3 Sekunden gedrückt halten – ein Kreis zeigt den Fortschritt. Wischen bricht ab.
 */
@Composable
private fun Header(look: Look, onOpenSettings: () -> Unit, holdEnabled: Boolean) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000L - now % 1000L)
        }
    }
    val scope = rememberCoroutineScope()
    val hold = remember { Animatable(0f) }
    val holdJob = remember { arrayOfNulls<Job>(1) }
    val dark = look.isDarkBackground()
    val textColor = if (dark) Color.White else TextDark
    val shadow = if (look.bgMode != "color") Shadow(Color.Black.copy(alpha = 0.6f), blurRadius = 10f) else null

    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .pointerInput(holdEnabled) {
                if (!holdEnabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    holdJob[0]?.cancel()
                    holdJob[0] = scope.launch {
                        hold.snapTo(0f)
                        hold.animateTo(1f, tween(durationMillis = 3000, easing = LinearEasing))
                        onOpenSettings()
                    }
                    // wischt der Finger, ist es kein Gedrückthalten (ältere Personen streichen oft über den Bildschirm)
                    waitForUpWithoutMove(down.position, viewConfiguration.touchSlop)
                    holdJob[0]?.cancel()
                    scope.launch { hold.snapTo(0f) }
                }
            }
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (look.showClock) {
                Text(
                    SimpleDateFormat("HH:mm", Locale.GERMAN).format(Date(now)),
                    style = TextStyle(fontSize = 64.sp, fontWeight = FontWeight.Bold, color = textColor, shadow = shadow),
                    maxLines = 1, softWrap = false,
                )
            }
            if (look.showDate) {
                Text(
                    SimpleDateFormat("EEEE, d. MMMM", Locale.GERMAN).format(Date(now)),
                    style = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Medium, color = textColor, shadow = shadow),
                    maxLines = 1,
                )
            }
        }
        if (hold.value > 0.05f) {
            CircularProgressIndicator(
                progress = { hold.value },
                modifier = Modifier.align(Alignment.CenterEnd).size(40.dp),
                color = textColor,
                strokeWidth = 4.dp,
            )
        }
    }
}

/** Farben einer Kachel je nach Kachelstil. */
private data class TileColors(val container: Color, val text: Color, val border: BorderStroke?, val textShadow: Shadow?)

private fun tileColors(look: Look, accent: Color?): TileColors = when (look.tileStyle) {
    "glass" -> TileColors(
        container = Color.White.copy(alpha = 0.18f),
        text = Color.White,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
        textShadow = Shadow(Color.Black.copy(alpha = 0.55f), blurRadius = 8f),
    )
    "light" -> TileColors(Color.White.copy(alpha = 0.95f), TextDark, null, null)
    else -> TileColors(
        // zarter Farbton passend zum Symbol
        container = lerp(Color.White, accent ?: Color(0xFF90A4AE), 0.20f).copy(alpha = 0.96f),
        text = TextDark,
        border = null,
        textShadow = null,
    )
}

@Composable
private fun HomeTile(item: HomeItem, look: Look, onClick: () -> Unit) {
    val base = when (look.columns) {
        1 -> 112
        2 -> 96
        3 -> 76
        else -> 56
    }
    val iconSize = (base * look.iconScale).dp
    val colors = tileColors(look, rememberAccent(item))

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = colors.container,
        border = colors.border,
        shadowElevation = if (look.tileStyle == "glass") 0.dp else 3.dp,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 18.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            ItemIcon(item, iconSize)
            if (look.showLabels) {
                Spacer(Modifier.height(10.dp))
                val fs = (if (look.columns >= 4) 16f else 21f) * look.textScale
                Text(
                    item.label,
                    style = TextStyle(
                        fontSize = fs.sp,
                        lineHeight = (fs * 1.15f).sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.text,
                        textAlign = TextAlign.Center,
                        shadow = colors.textShadow,
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Wartet auf das Loslassen – kehrt aber sofort zurück, sobald der Finger mehr als [slop] wischt. */
internal suspend fun AwaitPointerEventScope.waitForUpWithoutMove(start: Offset, slop: Float) {
    while (true) {
        val change = awaitPointerEvent().changes.firstOrNull() ?: return
        if (!change.pressed) return
        if ((change.position - start).getDistance() > slop) return
    }
}
