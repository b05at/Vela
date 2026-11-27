package at.b05.vela.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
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
import at.b05.vela.data.Images
import at.b05.vela.data.Look
import at.b05.vela.data.Store
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Ob Texte auf dem Hintergrund hell dargestellt werden müssen. */
fun Look.isDarkBackground(): Boolean = bgImage.isNotBlank() || Color(bgColor).luminance() < 0.45f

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

    Box(Modifier.fillMaxSize()) {
        HomeBackground(look)
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(horizontal = 16.dp)
        ) {
            Header(look, onOpenSettings)
            if (items.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "Noch keine Symbole ausgewählt.",
                        fontSize = 24.sp,
                        textAlign = TextAlign.Center,
                        color = if (look.isDarkBackground()) Color.White else Color(0xFF1A1A1A),
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(onClick = onOpenSettings, modifier = Modifier.heightIn(min = 64.dp)) {
                        Text("Einrichten", fontSize = 22.sp)
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(look.columns),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(items, key = { it.id }) { item ->
                        HomeTile(item, look) { onLaunch(item) }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeBackground(look: Look) {
    val bmp = remember(look.bgImage) { Images.load(look.bgImage) }
    Box(Modifier.fillMaxSize().background(Color(look.bgColor)))
    if (bmp != null) {
        Image(bmp, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        if (look.bgDim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = look.bgDim)))
    }
}

/**
 * Kopfzeile mit Uhr und Datum. Versteckter Zugang zu den Einstellungen:
 * 3 Sekunden gedrückt halten (ein Kreis zeigt den Fortschritt).
 */
@Composable
private fun Header(look: Look, onOpenSettings: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000L - now % 1000L)
        }
    }
    val scope = rememberCoroutineScope()
    val hold = remember { Animatable(0f) }
    val dark = look.isDarkBackground()
    val textColor = if (dark) Color.White else Color(0xFF1A1A1A)
    val shadow = if (look.bgImage.isNotBlank()) Shadow(Color.Black.copy(alpha = 0.6f), blurRadius = 8f) else null

    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val job = scope.launch {
                        hold.snapTo(0f)
                        hold.animateTo(1f, tween(durationMillis = 3000, easing = LinearEasing))
                        onOpenSettings()
                    }
                    waitForUpOrCancellation()
                    job.cancel()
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
                )
            }
            if (look.showDate) {
                Text(
                    SimpleDateFormat("EEEE, d. MMMM", Locale.GERMAN).format(Date(now)),
                    style = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Medium, color = textColor, shadow = shadow),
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

@Composable
private fun HomeTile(item: HomeItem, look: Look, onClick: () -> Unit) {
    val base = when (look.columns) {
        1 -> 112
        2 -> 96
        3 -> 72
        else -> 56
    }
    val iconSize = (base * look.iconScale).dp
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = Color.White.copy(alpha = 0.94f),
        shadowElevation = 3.dp,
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
                    fontSize = fs.sp,
                    lineHeight = (fs * 1.15f).sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1A1A1A),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
