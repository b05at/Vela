package at.b05.vela.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.b05.vela.data.AppEntry
import at.b05.vela.data.Apps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun AppRowIcon(pkg: String, cls: String, sizeDp: Int = 44) {
    val ctx = LocalContext.current
    val icon by produceState(initialValue = Apps.peekIcon(pkg, cls), pkg, cls) {
        value = withContext(Dispatchers.IO) { Apps.appIcon(ctx, pkg, cls) }
    }
    val b = icon?.image
    if (b != null) BitmapIcon(b, sizeDp.dp, rounded = false) else Spacer(Modifier.size(sizeDp.dp))
}

/**
 * App-Liste. Mehrfachauswahl (Startbildschirm) über [isChecked]/[onToggle],
 * Einzelauswahl (Ziel-App im Assistenten) über [onPick].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPickerScreen(
    title: String,
    onBack: () -> Unit,
    isChecked: ((AppEntry) -> Boolean)? = null,
    onToggle: ((AppEntry) -> Unit)? = null,
    onPick: ((AppEntry) -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val apps by produceState<List<AppEntry>?>(initialValue = null) {
        value = withContext(Dispatchers.IO) { Apps.launchable(ctx) }
    }
    var query by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Zurück") }
                },
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                placeholder = { Text("App suchen") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            val list = apps
            if (list == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                val filtered = list.filter { query.isBlank() || it.label.contains(query, ignoreCase = true) }
                LazyColumn(Modifier.fillMaxSize()) {
                    items(filtered, key = { it.packageName + "/" + it.className }) { app ->
                        val checked = isChecked?.invoke(app)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (onPick != null) onPick(app) else onToggle?.invoke(app)
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppRowIcon(app.packageName, app.className)
                            Spacer(Modifier.width(16.dp))
                            Text(app.label, fontSize = 18.sp, modifier = Modifier.weight(1f))
                            if (checked != null) Checkbox(checked = checked, onCheckedChange = { onToggle?.invoke(app) })
                        }
                    }
                }
            }
        }
    }
}
