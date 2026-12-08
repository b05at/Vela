package at.b05.vela.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.b05.vela.data.Apps
import at.b05.vela.data.HomeItem
import at.b05.vela.data.IconMode
import at.b05.vela.data.Images
import at.b05.vela.data.ItemType
import at.b05.vela.data.Look
import at.b05.vela.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Vela TV im Apple-TV-Stil: oben ein großes „Top Shelf“ mit der gerade gewählten App,
 * darunter ruhige 16:9-Kacheln, die sich beim Auswählen anheben. Schlicht, dunkel, ohne Ablenkung.
 */
@Composable
fun TvHomeScreen(
    store: Store,
    refreshKey: Int,
    onOpenSettings: () -> Unit,
    onLaunch: (HomeItem) -> Unit,
) {
    val ctx = LocalContext.current
    val look = store.look
    val items = remember(store.items, refreshKey) { store.items.filter { Apps.isAvailable(ctx, it) } }
    var focusedId by remember { mutableStateOf<String?>(null) }
    val focused = items.firstOrNull { it.id == focusedId } ?: items.firstOrNull()
    val firstFocus = remember { FocusRequester() }

    if (items.isNotEmpty()) {
        LaunchedEffect(items.first().id, refreshKey) {
            delay(150)
            runCatching { firstFocus.requestFocus() }
        }
    }

    Box(Modifier.fillMaxSize()) {
        TvBackground(look)
        Column(Modifier.fillMaxSize()) {
            // ---- Top Shelf ----
            Box(Modifier.fillMaxWidth().fillMaxHeight(0.46f)) {
                Crossfade(targetState = focused, animationSpec = tween(350), label = "shelf") { item ->
                    if (item != null) TopShelf(item, look) else Box(Modifier.fillMaxSize())
                }
                TvClock(look, onOpenSettings, Modifier.align(Alignment.TopEnd).padding(top = 28.dp, end = 56.dp))
            }

            // ---- Kacheln ----
            if (items.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Noch keine Apps ausgewählt – Einstellungen: oben bei der Uhr OK 3 Sekunden halten,\noder mit der App „Vela Setup“ am Handy einrichten.",
                        color = Color.White.copy(alpha = 0.8f), fontSize = 22.sp, textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(look.columns.coerceIn(3, 6)),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 56.dp, end = 56.dp, top = 12.dp, bottom = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(28.dp),
                    horizontalArrangement = Arrangement.spacedBy(36.dp),
                ) {
                    itemsIndexed(items, key = { _, it -> it.id }) { index, item ->
                        TvTile(
                            item = item,
                            look = look,
                            modifier = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier,
                            onFocused = { focusedId = item.id },
                            onClick = { onLaunch(item) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TvBackground(look: Look) {
    when (look.bgMode) {
        "system" -> Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f + look.bgDim)))
        "image" -> {
            val bmp = remember(look.bgImage) { Images.load(look.bgImage) }
            Box(Modifier.fillMaxSize().background(Color(0xFF0E0F13)))
            if (bmp != null) Image(bmp, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f + look.bgDim)))
        }
        else -> {
            val base = Color(look.bgColor)
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(lerp(base, Color.White, 0.06f), lerp(base, Color.Black, 0.35f)))
                )
            )
        }
    }
}

/** Großer Bereich oben: Banner bzw. Farbfläche der gewählten App, unten weich ausgeblendet. */
@Composable
private fun TopShelf(item: HomeItem, look: Look) {
    val ctx = LocalContext.current
    val accent = rememberAccent(item) ?: Color(0xFF3A4A63)
    val hero by produceState<ImageBitmap?>(null, item.id, item.iconMode, item.imagePath) {
        value = withContext(Dispatchers.IO) { heroImage(ctx, item) }
    }
    Box(Modifier.fillMaxSize()) {
        val h = hero
        if (h != null) {
            Image(h, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Box(
                Modifier.fillMaxSize().background(
                    Brush.linearGradient(listOf(lerp(accent, Color.White, 0.12f), lerp(accent, Color.Black, 0.55f)))
                )
            )
        }
        // Ausblenden nach unten in den Hintergrund
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.10f),
                    0.55f to Color.Black.copy(alpha = 0.25f),
                    1f to bottomColor(look),
                )
            )
        )
        Row(
            Modifier.align(Alignment.BottomStart).padding(start = 56.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ItemIcon(item, 72.dp)
            Spacer(Modifier.width(20.dp))
            Text(
                item.label,
                style = TextStyle(
                    fontSize = 40.sp, fontWeight = FontWeight.SemiBold, color = Color.White,
                    shadow = Shadow(Color.Black.copy(alpha = 0.6f), blurRadius = 12f),
                ),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun bottomColor(look: Look): Color = when (look.bgMode) {
    "color" -> lerp(Color(look.bgColor), Color.Black, 0.2f)
    else -> Color.Black.copy(alpha = 0.55f)
}

/** Großes Bild für das Top Shelf: TV-Banner der App, sonst eigenes Bild des Eintrags. */
private fun heroImage(ctx: android.content.Context, item: HomeItem): ImageBitmap? = when {
    item.iconMode == IconMode.IMAGE -> Images.load(item.imagePath)
    item.iconMode == IconMode.DEFAULT -> {
        val pkg = Apps.iconPackage(ctx, item)
        if (pkg.isBlank()) null else Apps.banner(ctx, pkg, if (item.type == ItemType.APP) item.className else "")
    }
    else -> null
}

@Composable
private fun TvTile(
    item: HomeItem,
    look: Look,
    modifier: Modifier,
    onFocused: () -> Unit,
    onClick: () -> Unit,
) {
    val ctx = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val isFocused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (isFocused) 1.12f else 1f, tween(180), label = "lift")
    val elevation by animateDpAsState(if (isFocused) 24.dp else 4.dp, tween(180), label = "shadow")
    val accent = rememberAccent(item) ?: Color(0xFF4A5568)

    val banner by produceState<ImageBitmap?>(null, item.id, item.iconMode) {
        value = if (item.iconMode == IconMode.DEFAULT && item.type == ItemType.APP) {
            withContext(Dispatchers.IO) { Apps.banner(ctx, item.packageName, item.className) }
        } else null
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .onFocusChanged { if (it.isFocused) onFocused() }
                .scale(scale)
                .shadow(elevation, RoundedCornerShape(16.dp), clip = false),
            shape = RoundedCornerShape(16.dp),
            color = Color.Transparent,
            interactionSource = interaction,
        ) {
            Box(Modifier.fillMaxSize()) {
                val b = banner
                if (b != null) {
                    Image(b, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    val bg = when (look.tileStyle) {
                        "light" -> Brush.verticalGradient(listOf(Color(0xFFF7F8FA), Color(0xFFDDE2E8)))
                        "glass" -> Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.10f)))
                        else -> Brush.linearGradient(listOf(lerp(accent, Color.White, 0.18f), lerp(accent, Color.Black, 0.30f)))
                    }
                    Box(Modifier.fillMaxSize().background(bg), contentAlignment = Alignment.Center) {
                        ItemIcon(item, 64.dp * look.iconScale)
                    }
                }
                // Glanzlicht wie bei tvOS, nur auf der gewählten Kachel
                if (isFocused) {
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.linearGradient(
                                0f to Color.White.copy(alpha = 0.22f),
                                0.45f to Color.Transparent,
                            )
                        )
                    )
                }
            }
        }
        if (look.showLabels || isFocused) {
            Spacer(Modifier.height(if (isFocused) 16.dp else 10.dp))
            Text(
                item.label,
                style = TextStyle(
                    fontSize = (20f * look.textScale).sp,
                    fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Normal,
                    color = Color.White.copy(alpha = if (isFocused) 1f else 0.72f),
                    textAlign = TextAlign.Center,
                    shadow = Shadow(Color.Black.copy(alpha = 0.5f), blurRadius = 6f),
                ),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Uhr oben rechts – fokussierbar; OK 3 Sekunden halten öffnet die Einstellungen. */
@Composable
private fun TvClock(look: Look, onOpenSettings: () -> Unit, modifier: Modifier) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000L - now % 1000L)
        }
    }
    val scope = rememberCoroutineScope()
    val hold = remember { Animatable(0f) }
    val job = remember { arrayOfNulls<Job>(1) }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shadow = Shadow(Color.Black.copy(alpha = 0.6f), blurRadius = 10f)

    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (focused) Color.White.copy(alpha = 0.16f) else Color.Transparent)
            .onPreviewKeyEvent { e ->
                if (e.key == Key.DirectionCenter || e.key == Key.Enter || e.key == Key.NumPadEnter) {
                    if (e.type == KeyEventType.KeyDown && e.nativeKeyEvent.repeatCount == 0) {
                        job[0]?.cancel()
                        job[0] = scope.launch {
                            hold.snapTo(0f)
                            hold.animateTo(1f, tween(3000, easing = LinearEasing))
                            onOpenSettings()
                        }
                    }
                    if (e.type == KeyEventType.KeyUp) {
                        job[0]?.cancel()
                        scope.launch { hold.snapTo(0f) }
                    }
                    true
                } else false
            }
            .focusable(interactionSource = interaction)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (hold.value > 0.05f) {
                CircularProgressIndicator(progress = { hold.value }, modifier = Modifier.size(28.dp), color = Color.White, strokeWidth = 3.dp)
                Spacer(Modifier.width(12.dp))
            }
            Column(horizontalAlignment = Alignment.End) {
                if (look.showClock) {
                    Text(
                        SimpleDateFormat("HH:mm", Locale.GERMAN).format(Date(now)),
                        style = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Medium, color = Color.White, shadow = shadow),
                    )
                }
                if (look.showDate) {
                    Text(
                        SimpleDateFormat("EEEE, d. MMMM", Locale.GERMAN).format(Date(now)),
                        style = TextStyle(fontSize = 18.sp, color = Color.White.copy(alpha = 0.85f), shadow = shadow),
                    )
                }
                if (focused) {
                    Text(
                        "OK 3 Sek. halten: Einstellungen",
                        style = TextStyle(fontSize = 14.sp, color = Color.White.copy(alpha = 0.75f), shadow = shadow),
                    )
                }
            }
        }
    }
}
