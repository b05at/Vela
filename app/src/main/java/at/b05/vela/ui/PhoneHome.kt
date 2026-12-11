package at.b05.vela.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.b05.vela.data.AppEntry
import at.b05.vela.data.Apps
import at.b05.vela.data.HomeItem
import at.b05.vela.data.Look
import at.b05.vela.data.Store
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Dock unten wie bei einem Handy: bis zu 5 Lieblings-Apps, optional ein Knopf für alle Apps.
 * Ist „Einstellungen über das Dock“ gewählt, öffnet 3 Sekunden Gedrückthalten der Dock-Fläche die Einstellungen.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Dock(
    items: List<HomeItem>,
    look: Look,
    showDrawerButton: Boolean,
    holdForSettings: Boolean,
    onLaunch: (HomeItem) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val hold = remember { Animatable(0f) }
    val job = remember { arrayOfNulls<Job>(1) }
    val dark = look.isDarkBackground()
    val iconSize = (58 * look.iconScale).coerceIn(44f, 76f).dp

    Box(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp)) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(holdForSettings) {
                    if (!holdForSettings) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        job[0]?.cancel()
                        job[0] = scope.launch {
                            hold.snapTo(0f)
                            hold.animateTo(1f, tween(3000, easing = LinearEasing))
                            onOpenSettings()
                        }
                        waitForUpWithoutMove(down.position, viewConfiguration.touchSlop)
                        job[0]?.cancel()
                        scope.launch { hold.snapTo(0f) }
                    }
                },
            shape = RoundedCornerShape(30.dp),
            color = if (dark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.80f),
            shadowElevation = if (dark) 0.dp else 4.dp,
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { item ->
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .combinedClickable(onClick = { onLaunch(item) })
                            .padding(4.dp)
                    ) { ItemIcon(item, iconSize) }
                }
                if (showDrawerButton) {
                    Box(
                        Modifier
                            .size(iconSize + 8.dp)
                            .clip(CircleShape)
                            .combinedClickable(onClick = onOpenDrawer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier.size(iconSize).clip(RoundedCornerShape(iconSize * 0.26f))
                                .background(if (dark) Color.White.copy(alpha = 0.22f) else Color(0xFFE3E8EF)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.Apps, "Alle Apps", tint = if (dark) Color.White else Color(0xFF1A1A1A), modifier = Modifier.size(iconSize * 0.55f))
                        }
                    }
                }
                if (items.isEmpty() && !showDrawerButton) {
                    Text(
                        "Dock – 3 Sekunden halten für Einstellungen",
                        color = if (dark) Color.White.copy(alpha = 0.7f) else Color(0xFF555555), fontSize = 14.sp,
                        modifier = Modifier.padding(vertical = 14.dp),
                    )
                }
            }
        }
        if (hold.value > 0.05f) {
            CircularProgressIndicator(
                progress = { hold.value },
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp).size(28.dp),
                strokeWidth = 3.dp,
                color = if (dark) Color.White else Color(0xFF1565C0),
            )
        }
    }
}

/** Kleiner Knopf „Alle Apps“, wenn kein Dock angezeigt wird. */
@Composable
fun DrawerButton(look: Look, onClick: () -> Unit) {
    val dark = look.isDarkBackground()
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (dark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.85f),
    ) {
        Row(Modifier.padding(horizontal = 22.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Apps, null, tint = if (dark) Color.White else Color(0xFF1A1A1A))
            Spacer(Modifier.size(8.dp))
            Text("Alle Apps", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = if (dark) Color.White else Color(0xFF1A1A1A))
        }
    }
}

/**
 * App-Übersicht: alle installierten Apps mit großer Schrift und Suche.
 * Lange drücken legt eine App auf den Startbildschirm.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppDrawer(store: Store, look: Look, onClose: () -> Unit, onOpen: (AppEntry) -> Unit) {
    val ctx = LocalContext.current
    BackHandler(onBack = onClose)
    val apps by produceState<List<AppEntry>?>(null) { value = withContext(Dispatchers.IO) { Apps.launchable(ctx) } }
    var query by remember { mutableStateOf("") }
    val dark = look.isDarkBackground()
    val fg = if (dark) Color.White else Color(0xFF1A1A1A)

    Box(
        Modifier
            .fillMaxSize()
            .background(if (dark) Color(0xF0101318) else Color(0xF5F5F7FA))
            .systemBarsPadding()
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    leadingIcon = { Icon(Icons.Filled.Search, null, tint = fg) },
                    placeholder = { Text("App suchen", color = fg.copy(alpha = 0.6f)) },
                    shape = RoundedCornerShape(50),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = fg, unfocusedTextColor = fg,
                        unfocusedBorderColor = fg.copy(alpha = 0.3f), focusedBorderColor = fg.copy(alpha = 0.6f),
                        cursorColor = fg,
                    ),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Schließen", tint = fg) }
            }
            Spacer(Modifier.height(8.dp))
            val list = apps
            if (list == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                val filtered = list.filter { query.isBlank() || it.label.contains(query.trim(), ignoreCase = true) }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(filtered, key = { it.packageName + "/" + it.className }) { app ->
                        Column(
                            Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .combinedClickable(
                                    onClick = { onOpen(app) },
                                    onLongClick = {
                                        if (!store.hasApp(app)) {
                                            store.toggleApp(app)
                                            Toast.makeText(ctx, "„${app.label}“ liegt jetzt am Startbildschirm", Toast.LENGTH_SHORT).show()
                                        } else {
                                            Toast.makeText(ctx, "„${app.label}“ ist schon am Startbildschirm", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                )
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            AppRowIcon(app.packageName, app.className, 56)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                app.label, fontSize = 14.sp, color = fg, maxLines = 2, textAlign = TextAlign.Center,
                                overflow = TextOverflow.Ellipsis, lineHeight = 16.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}
