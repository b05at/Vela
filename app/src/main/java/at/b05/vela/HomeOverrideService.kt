package at.b05.vela

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

/**
 * Nur Vela TV: übernimmt die Home-Taste auf Google TV / Android TV (wie Projectivy).
 * Sobald der System-Startbildschirm in den Vordergrund kommt (Home-Taste, Zurück aus einer App,
 * Einschalten), holt der Dienst sofort Vela nach vorne. Google TV bleibt dabei installiert.
 */
class HomeOverrideService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastLaunch = 0L
    private var systemLaunchers: Set<String> = emptySet()

    override fun onServiceConnected() {
        super.onServiceConnected()
        systemLaunchers = findSystemLaunchers(this)
        instance = this
        scheduleSleep()
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    // ---------- Schlaf-Timer ----------

    private val sleepRunnable = Runnable { goToSleep() }
    private val warnRunnable = Runnable {
        android.widget.Toast.makeText(this, "Vela: Der Fernseher schaltet sich in 1 Minute aus", android.widget.Toast.LENGTH_LONG).show()
    }

    /** Plant den Schlaf-Timer neu (nach Änderung oder nach Neustart des Dienstes). */
    fun scheduleSleep() {
        handler.removeCallbacks(sleepRunnable)
        handler.removeCallbacks(warnRunnable)
        val at = sleepAt(this)
        if (at <= 0) return
        val delay = at - System.currentTimeMillis()
        if (delay <= 0) {
            // abgelaufen, während der Fernseher aus war – nicht nachträglich ausschalten
            setSleepAt(this, 0)
            return
        }
        handler.postDelayed(sleepRunnable, delay)
        if (delay > 70_000) handler.postDelayed(warnRunnable, delay - 60_000)
    }

    /** Bildschirm aus = Standby; über HDMI-CEC schaltet sich meist auch der Fernseher aus. */
    private fun goToSleep() {
        setSleepAt(this, 0)
        performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (!isOverrideOn(this)) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName) return
        if (pkg in systemLaunchers || pkg in KNOWN_LAUNCHERS) bringVelaToFront()
    }

    /** Manche Geräte melden die Home-Taste auch direkt – dann reagieren wir noch schneller. */
    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_HOME && event.action == KeyEvent.ACTION_UP && isOverrideOn(this)) {
            handler.postDelayed({ bringVelaToFront() }, 120)
        }
        return false // Taste nicht schlucken
    }

    override fun onInterrupt() {}

    private fun bringVelaToFront() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastLaunch < 700) return
        lastLaunch = now
        runCatching {
            startActivity(
                Intent(this, HomeActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            )
        }
    }

    companion object {
        /** Stock-Startbildschirme gängiger TV-Systeme. */
        val KNOWN_LAUNCHERS = setOf(
            "com.google.android.apps.tv.launcherx",   // Google TV
            "com.google.android.tvlauncher",          // Android TV
            "com.google.android.leanbacklauncher",    // älteres Android TV
            "com.amazon.tv.launcher",                 // Fire TV
            "com.tcl.home", "com.mitv.tvhome", "com.android.tv.launcher",
        )

        @Volatile
        var instance: HomeOverrideService? = null

        private const val KEY_SLEEP = "sleep_at"

        /** Gesamtdauer des laufenden Timers in Minuten (für den Fortschrittsring). */
        fun sleepTotal(ctx: Context): Int = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt("sleep_total", 0)

        fun sleepAt(ctx: Context): Long = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(KEY_SLEEP, 0L)

        private fun setSleepAt(ctx: Context, at: Long) {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(KEY_SLEEP, at).apply()
        }

        /**
         * Schlaf-Timer setzen (0 = aus). Braucht den laufenden Home-Tasten-Dienst,
         * weil nur eine Bedienungshilfe den Fernseher ohne Systemrechte in Standby schicken darf.
         * @return false, wenn der Dienst nicht läuft
         */
        fun setSleepTimer(ctx: Context, minutes: Int): Boolean {
            ensureEnabled(ctx)
            // Ohne laufenden (oder gerade startenden) Dienst würde der Ring einen Timer zeigen, der nie auslöst
            if (minutes > 0 && instance == null && !isServiceEnabled(ctx)) return false
            setSleepAt(ctx, if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L)
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt("sleep_total", minutes).apply()
            val svc = instance ?: return minutes <= 0
            svc.handler.post { svc.scheduleSleep() }
            return true
        }

        private const val PREFS = "vela_tv"
        private const val KEY_ON = "home_override"

        fun isOverrideOn(ctx: Context): Boolean =
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ON, true)

        fun setOverrideOn(ctx: Context, on: Boolean) {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ON, on).apply()
        }

        fun component(ctx: Context) = ComponentName(ctx, HomeOverrideService::class.java)

        fun isServiceEnabled(ctx: Context): Boolean {
            val enabled = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            val me = component(ctx)
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == me }
        }

        /**
         * Selbstreparatur: Hat „Vela Setup“ per ADB die Berechtigung WRITE_SECURE_SETTINGS erteilt,
         * schaltet Vela den Home-Tasten-Dienst selbst wieder ein (z. B. nach einem Google-TV-Update).
         */
        fun ensureEnabled(ctx: Context) {
            if (!isOverrideOn(ctx) || isServiceEnabled(ctx)) return
            if (ctx.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") != PackageManager.PERMISSION_GRANTED) return
            runCatching {
                val cr = ctx.contentResolver
                val me = component(ctx).flattenToString()
                val current = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
                val list = current.split(':').filter { it.isNotBlank() && it != me } + me
                Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, list.joinToString(":"))
                Settings.Secure.putString(cr, Settings.Secure.ACCESSIBILITY_ENABLED, "1")
            }
        }

        /** ADB-Befehle, falls sich die Bedienungshilfe am Gerät nicht einschalten lässt (gesperrte Einstellungen). */
        fun adbCommands(ctx: Context): String {
            val c = component(ctx).flattenToString()
            return "adb shell appops set ${ctx.packageName} ACCESS_RESTRICTED_SETTINGS allow\n" +
                "adb shell settings put secure enabled_accessibility_services $c\n" +
                "adb shell settings put secure accessibility_enabled 1"
        }

        /** Alle Startbildschirm-Apps außer Vela (falls das Gerät einen eigenen Hersteller-Launcher hat). */
        fun findSystemLaunchers(ctx: Context): Set<String> = runCatching {
            @Suppress("DEPRECATION")
            ctx.packageManager.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_ALL
            ).map { it.activityInfo.packageName }
                .filter {
                    it != ctx.packageName && it != "android" &&
                        !it.contains("settings", ignoreCase = true) &&
                        !it.contains("setupwraith", ignoreCase = true) && !it.contains("setupwizard", ignoreCase = true)
                }
                .toSet()
        }.getOrDefault(emptySet())
    }
}
