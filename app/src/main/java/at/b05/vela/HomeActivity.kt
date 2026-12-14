package at.b05.vela

import android.content.Intent
import android.graphics.drawable.ColorDrawable
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.runtime.mutableIntStateOf
import at.b05.vela.data.Apps
import at.b05.vela.data.HomeItem
import at.b05.vela.ui.HomeScreen
import at.b05.vela.ui.TvHomeScreen
import at.b05.vela.ui.VelaTheme
import at.b05.vela.ui.isDarkBackground

/** Der eigentliche Startbildschirm – bewusst ohne App-Übersicht. */
@OptIn(ExperimentalFoundationApi::class)
class HomeActivity : ComponentActivity() {

    private val refresh = mutableIntStateOf(0)
    /** Zählt Drücke auf die Home-Taste – Vela TV springt dann an den Anfang der App-Liste. */
    private val homePressed = mutableIntStateOf(0)
    /** true, wenn Vela seit dem letzten Anzeigen nicht verlassen wurde (zwischen onResume und onStop). */
    private var visible = false

    override fun onStop() {
        visible = false
        super.onStop()
    }
    private var lastLaunch = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = VelaApp.store
        store.seedIfFirstRun(this)
        androidx.core.content.ContextCompat.registerReceiver(
            this, packageReceiver,
            android.content.IntentFilter().apply {
                addAction(Intent.ACTION_PACKAGE_ADDED)
                addAction(Intent.ACTION_PACKAGE_REMOVED)
                addAction(Intent.ACTION_PACKAGE_CHANGED)
                addAction(Intent.ACTION_PACKAGE_REPLACED)
                addDataScheme("package")
            },
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        // Symbole schon vorab im Hintergrund laden, damit der erste Bildlauf flüssig ist
        Thread {
            store.items.forEach { item ->
                runCatching {
                    Apps.defaultIcon(this, item)
                    if (BuildConfig.IS_TV && item.type == at.b05.vela.data.ItemType.APP) Apps.banner(this, item.packageName, item.className)
                }
            }
        }.start()

        // Zurück-Taste tut am Startbildschirm nichts
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {}
        })

        setContent {
            VelaTheme {
              // Kein „Dehnen“ beim Überziehen von Listen: sonst wirken Uhr und Schrift verzerrt und fett
              CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
                val dark = store.look.isDarkBackground()
                val systemWallpaper = store.look.bgMode == "system"
                LaunchedEffect(systemWallpaper) { applyWallpaperMode(systemWallpaper) }
                val hideBar = store.look.hideTaskbar
                LaunchedEffect(hideBar) { applySystemBars() }
                LaunchedEffect(dark) {
                    val transparent = android.graphics.Color.TRANSPARENT
                    enableEdgeToEdge(
                        statusBarStyle = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent),
                        navigationBarStyle = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent),
                    )
                }
                if (BuildConfig.IS_TV) {
                    TvHomeScreen(
                        store = store,
                        refreshKey = refresh.intValue,
                        homeKey = homePressed.intValue,
                        onOpenSettings = { openSettings() },
                        onLaunch = { launch(it) },
                    )
                } else {
                    HomeScreen(
                        store = store,
                        refreshKey = refresh.intValue,
                        tv = false,
                        onOpenSettings = { openSettings() },
                        onLaunch = { launch(it) },
                    )
                }
              }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Nur wenn Vela schon zu sehen war: erneutes Drücken von Home springt an den Anfang.
        // Beim Zurückkommen aus einer App bleibt die zuletzt gewählte App ausgewählt.
        if (visible) homePressed.intValue++
    }

    private val isTablet get() = resources.configuration.smallestScreenWidthDp >= 600

    /**
     * Tablets (z. B. Lenovo): Die System-Taskleiste blendet sich beim Zurückkehren aus der App-Übersicht
     * manchmal über Vela ein. Am Startbildschirm wird sie deshalb ausgeblendet – Wischen vom Rand holt sie kurz zurück.
     */
    private fun applySystemBars() {
        if (BuildConfig.IS_TV) return
        val c = WindowCompat.getInsetsController(window, window.decorView)
        if (isTablet && VelaApp.store.look.hideTaskbar) {
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            c.hide(WindowInsetsCompat.Type.navigationBars())
        } else {
            c.show(WindowInsetsCompat.Type.navigationBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applySystemBars()
            // nach der Rückkehr aus der App-Übersicht blendet das System die Leiste teils verzögert ein
            window.decorView.postDelayed({ applySystemBars() }, 400)
        }
    }

    /** Nur bei Installation/Update/Entfernen einer App die Symbole neu laden. */
    private val packageReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context, intent: Intent) {
            Apps.clearIconCache()
            refresh.intValue++
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(packageReceiver) }
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        visible = true
        refresh.intValue++
        if (BuildConfig.IS_TV) HomeOverrideService.ensureEnabled(this)
    }

    /** Systemhintergrund: Fenster durchsichtig machen, damit Android das Hintergrundbild darunter zeichnet. */
    private fun applyWallpaperMode(system: Boolean) {
        if (system) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            window.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
            window.setBackgroundDrawable(ColorDrawable(0xFFF5F7FA.toInt()))
        }
    }

    private fun openSettings() {
        startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun launch(item: HomeItem) {
        // Schutz vor versehentlichem Doppeltippen
        val now = SystemClock.elapsedRealtime()
        if (now - lastLaunch < 1200) return
        lastLaunch = now
        if (!Apps.launch(this, item)) {
            Toast.makeText(this, "„${item.label}“ konnte nicht geöffnet werden", Toast.LENGTH_LONG).show()
        }
    }
}
