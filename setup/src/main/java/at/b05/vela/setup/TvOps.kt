package at.b05.vela.setup

import android.util.Base64
import at.b05.vela.setup.adb.AdbManager
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Ein vorinstallierter Startbildschirm des Fernsehers. */
data class StockLauncher(val pkg: String, val label: String, val installed: Boolean, val disabled: Boolean)

data class TvPackage(val pkg: String, val label: String, val system: Boolean, val disabled: Boolean)

data class TvStatus(
    val model: String,
    val sdk: Int,
    val velaVersion: String?,
    val velaIsHome: Boolean,
    val homeComponent: String,
    val homeServiceOn: Boolean,
    val launchers: List<StockLauncher>,
    val setupwraith: StockLauncher,
    val device: String = "",
    val manufacturer: String = "",
)

/**
 * Alle Aktionen am Fernseher über ADB. Läuft immer im Hintergrund-Thread.
 * Vorbild für das Deaktivieren des System-Launchers: github.com/gathin23/cleanyourtv (pm disable-user, umkehrbar).
 */
class TvOps(private val adb: AdbManager) {

    companion object {
        const val VELA_PKG = "at.b05.vela.tv"
        const val VELA_HOME = "$VELA_PKG/at.b05.vela.HomeActivity"
        const val VELA_SERVICE = "$VELA_PKG/at.b05.vela.HomeOverrideService"
        const val CONFIG_URI = "content://$VELA_PKG.config"

        /** Vorinstallierte Startbildschirme – werden nur deaktiviert, nie deinstalliert. */
        val STOCK = listOf(
            "com.google.android.apps.tv.launcherx" to "Google TV Startbildschirm",
            "com.google.android.tvlauncher" to "Android TV Startbildschirm",
            "com.google.android.leanbacklauncher" to "Android TV (alt)",
            "com.mitv.tvhome" to "Xiaomi PatchWall",
        )

        /**
         * Google-TV-Einrichtung: übernimmt auf manchen Geräten die Home-Taste, sobald der Launcher fehlt.
         * Achtung (laut cleanyourtv): Ohne sie funktioniert Casten vom Handy nach einem Neustart nicht mehr,
         * und gehört ihr das gespeicherte WLAN, löscht Android dieses beim Deaktivieren.
         */
        const val SETUPWRAITH = "com.google.android.tungsten.setupwraith"

        /** Diese Pakete bietet die Debloat-Liste nie an (System, Vela, Startbildschirm). */
        val PROTECTED = setOf(
            "android", "com.android.systemui", "com.android.settings", "com.android.tv.settings",
            "com.android.packageinstaller", "com.google.android.packageinstaller",
            "com.android.permissioncontroller", "com.google.android.permissioncontroller",
            "com.google.android.gms", "com.google.android.gsf", "com.android.vending",
            "com.android.bluetooth", "com.android.networkstack", "com.google.android.networkstack",
            "com.android.shell", "com.android.inputdevices", "com.android.location.fused",
            "com.google.android.tvkeyboard", "com.google.android.inputmethod.latin", "com.android.webview",
            "com.google.android.webview", "com.google.android.ext.services", "com.android.externalstorage",
            "com.android.providers.settings", "com.android.providers.media", "com.android.server.telecom",
            "at.b05.vela.tv", "at.b05.vela", SETUPWRAITH,
        ) + STOCK.map { it.first }

        private val http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(120, TimeUnit.SECONDS).build()
    }

    fun sh(cmd: String): String = adb.shell(cmd).trim()

    fun status(): TvStatus {
        val model = sh("getprop ro.product.model")
        val sdk = sh("getprop ro.build.version.sdk").toIntOrNull() ?: 0
        val version = Regex("versionName=(\\S+)").find(sh("dumpsys package $VELA_PKG | grep versionName"))?.groupValues?.get(1)
        val home = homeComponent()
        val services = sh("settings get secure enabled_accessibility_services")
        val all = sh("pm list packages").lines().map { it.removePrefix("package:").trim() }.toSet()
        val disabled = sh("pm list packages -d").lines().map { it.removePrefix("package:").trim() }.toSet()
        return TvStatus(
            model = model,
            sdk = sdk,
            velaVersion = version,
            velaIsHome = home.startsWith(VELA_PKG),
            homeComponent = home,
            homeServiceOn = services.split(':').any { it.trim() == VELA_SERVICE || it.trim() == "$VELA_PKG/.HomeOverrideService" },
            launchers = STOCK.map { (pkg, label) -> StockLauncher(pkg, label, pkg in all, pkg in disabled) },
            setupwraith = StockLauncher(SETUPWRAITH, "Google TV Einrichtung", SETUPWRAITH in all, SETUPWRAITH in disabled),
            device = sh("getprop ro.product.device"),
            manufacturer = sh("getprop ro.product.manufacturer"),
        )
    }

    /** Welche App Android für die Home-Taste nimmt. */
    fun homeComponent(): String =
        sh("cmd package resolve-activity --brief -a android.intent.action.MAIN -c android.intent.category.HOME")
            .lines().map { it.trim() }.lastOrNull { it.contains('/') } ?: ""

    // ---------- Installation ----------

    /** Lädt die neueste Vela-TV-APK aus den GitHub-Releases. */
    fun downloadVelaTv(): Pair<String, ByteArray> {
        val rel = http.newCall(
            Request.Builder().url("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest")
                .header("Accept", "application/vnd.github+json").header("User-Agent", "Vela-Setup").build()
        ).execute().use { r ->
            if (!r.isSuccessful) throw IOException("GitHub: HTTP ${r.code}")
            JSONObject(r.body!!.string())
        }
        val assets = rel.getJSONArray("assets")
        val asset = (0 until assets.length()).map { assets.getJSONObject(it) }
            .firstOrNull { it.optString("name").contains("-TV-") && it.optString("name").endsWith(".apk") }
            ?: throw IOException("Keine Vela-TV-APK im Release gefunden")
        val bytes = http.newCall(
            Request.Builder().url(asset.getString("browser_download_url")).header("User-Agent", "Vela-Setup").build()
        ).execute().use { r ->
            if (!r.isSuccessful) throw IOException("Download: HTTP ${r.code}")
            r.body!!.bytes()
        }
        return rel.optString("tag_name").removePrefix("v") to bytes
    }

    fun installVela(apk: ByteArray, onProgress: (Float) -> Unit): String {
        val res = adb.install(apk, onProgress)
        if (!res.contains("Success")) throw IOException("Installation fehlgeschlagen: $res")
        return res
    }

    // ---------- Startbildschirm ----------

    /** Vela als Standard-Startbildschirm festlegen und Selbstreparatur der Home-Taste erlauben. */
    fun setVelaAsHome(): String {
        val log = StringBuilder()
        log.appendLine(sh("cmd package set-home-activity --user 0 $VELA_HOME"))
        log.appendLine(sh("cmd role add-role-holder --user 0 android.app.role.HOME $VELA_PKG 2>&1"))
        log.appendLine(sh("pm grant $VELA_PKG android.permission.WRITE_SECURE_SETTINGS 2>&1"))
        // Vela darf sich selbst aktualisieren (tägliches Auto-Update ohne Vela Setup)
        log.appendLine(sh("appops set $VELA_PKG REQUEST_INSTALL_PACKAGES allow 2>&1"))
        return log.toString().trim()
    }

    /** Home-Tasten-Dienst (Bedienungshilfe) einschalten – wie Projectivy, ohne Fummeln am Fernseher. */
    fun enableHomeService(): String {
        val log = StringBuilder()
        log.appendLine(sh("appops set $VELA_PKG ACCESS_RESTRICTED_SETTINGS allow 2>&1"))
        log.appendLine(sh("pm grant $VELA_PKG android.permission.WRITE_SECURE_SETTINGS 2>&1"))
        val current = sh("settings get secure enabled_accessibility_services")
            .takeIf { it != "null" }.orEmpty()
        val list = current.split(':').map { it.trim() }.filter { it.isNotBlank() && it != VELA_SERVICE } + VELA_SERVICE
        log.appendLine(sh("settings put secure enabled_accessibility_services ${list.joinToString(":")}"))
        log.appendLine(sh("settings put secure accessibility_enabled 1"))
        return log.toString().trim()
    }

    /**
     * System-Startbildschirm deaktivieren (pm disable-user, umkehrbar). Sicherheitsnetz:
     * vorher muss Vela installiert sein; landet die Home-Taste danach nicht bei Vela, wird alles zurückgenommen.
     */
    fun disableStockLaunchers(includeSetup: Boolean): List<String> {
        val st = status()
        if (st.velaVersion == null) throw IOException("Bitte zuerst Vela TV installieren")
        if (includeSetup && st.setupwraith.installed && !st.setupwraith.disabled) {
            val owners = sh("dumpsys wifi | grep -o 'cname=[^ ]*'")
            if (owners.contains(SETUPWRAITH)) throw IOException(
                "Das gespeicherte WLAN gehört der Google-TV-Einrichtung – beim Abschalten wäre der Fernseher offline. " +
                    "Am Fernseher unter Netzwerk das WLAN einmal entfernen und neu verbinden, dann erneut versuchen."
            )
        }
        setVelaAsHome()
        val changed = mutableListOf<String>()
        val targets = st.launchers.filter { it.installed && !it.disabled }.map { it.pkg } +
            if (includeSetup && st.setupwraith.installed && !st.setupwraith.disabled) listOf(SETUPWRAITH) else emptyList()
        targets.forEach { pkg ->
            val out = sh("pm disable-user --user 0 $pkg 2>&1")
            if (out.contains("disabled", ignoreCase = true)) changed += pkg
        }
        setVelaAsHome()
        val home = homeComponent()
        if (!home.startsWith(VELA_PKG)) {
            changed.forEach { sh("pm enable --user 0 $it") }
            if (!includeSetup && home.contains("setupwraith")) throw IOException(
                "Auf diesem Gerät übernimmt dann die Google-TV-Einrichtung die Home-Taste. " +
                    "Option „Auch Google-TV-Einrichtung abschalten“ wählen (Casten vom Handy geht danach nicht mehr) " +
                    "oder den System-Startbildschirm eingeschaltet lassen – der Home-Tasten-Dienst bringt dich trotzdem zu Vela."
            )
            throw IOException("Home-Taste landet nicht bei Vela ($home) – Änderungen wurden zurückgenommen")
        }
        sh("am start -a android.intent.action.MAIN -c android.intent.category.HOME")
        return changed
    }

    /** Alle System-Startbildschirme wieder einschalten. */
    fun restoreStockLaunchers(): String {
        val log = StringBuilder()
        (STOCK.map { it.first } + SETUPWRAITH).forEach { pkg -> log.appendLine("$pkg: " + sh("pm enable --user 0 $pkg 2>&1")) }
        return log.toString().trim()
    }

    fun openVela() = sh("am start -n $VELA_HOME")

    // ---------- Konfiguration ----------

    private fun queryB64(path: String): String {
        val out = sh("content query --uri $CONFIG_URI/$path")
        val b64 = out.substringAfter("b64=", "").trim()
        if (b64.isBlank()) throw IOException("Vela TV antwortet nicht (installiert? aktuelle Version?)\n$out")
        return String(Base64.decode(b64, Base64.DEFAULT))
    }

    fun readConfig(): JSONObject = JSONObject(queryB64("config"))

    fun readApps(): JSONArray = JSONArray(queryB64("apps"))

    /** Alle Pakete mit Namen (über Vela TV); ältere Vela-Versionen: nur Paketnamen. */
    fun packages(): List<TvPackage> {
        val disabled = sh("pm list packages -d").lines().map { it.removePrefix("package:").trim() }.toSet()
        return runCatching {
            val arr = JSONArray(queryB64("packages"))
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val pkg = o.getString("pkg")
                TvPackage(pkg, o.optString("label", pkg), o.optBoolean("system"), pkg in disabled)
            }
        }.getOrElse {
            sh("pm list packages").lines().map { it.removePrefix("package:").trim() }.filter { it.isNotBlank() }
                .map { TvPackage(it, it, true, it in disabled) }
        }.sortedBy { it.label.lowercase() }
    }

    fun setEnabled(pkg: String, enabled: Boolean): String =
        if (enabled) sh("pm enable --user 0 $pkg 2>&1") else sh("pm disable-user --user 0 $pkg 2>&1")

    /** Hintergrundbild auf den Fernseher laden: erst nach /data/local/tmp, dann an Vela TV übergeben. */
    fun uploadBackground(jpeg: ByteArray, onProgress: (Float) -> Unit): String {
        val tmp = "/data/local/tmp/vela-background.jpg"
        adb.execWithInput("head -c ${jpeg.size} > $tmp", jpeg, onProgress)
        val size = sh("stat -c %s $tmp 2>/dev/null").toLongOrNull() ?: 0L
        if (size != jpeg.size.toLong()) throw IOException("Übertragung unvollständig ($size von ${jpeg.size} Bytes)")
        val out = sh("content write --uri $CONFIG_URI/background < $tmp 2>&1")
        sh("rm -f $tmp")
        // Vela TV verkleinert und speichert das Bild im Hintergrund – kurz warten und prüfen
        repeat(20) {
            Thread.sleep(500)
            if (readConfig().optJSONObject("look")?.optString("bgMode") == "image") return "Hintergrund gesetzt"
        }
        throw IOException("Vela TV hat das Bild nicht übernommen. ${out.take(200)}")
    }

    fun clearBackground(): String {
        val out = sh("content call --uri $CONFIG_URI --method clearBackground")
        if (!out.contains("result=ok")) throw IOException("Löschen fehlgeschlagen: $out")
        return "Hintergrund gelöscht"
    }

    fun writeConfig(cfg: JSONObject) {
        val b64 = Base64.encodeToString(cfg.toString().toByteArray(), Base64.NO_WRAP)
        val out = sh("content call --uri $CONFIG_URI --method set --arg $b64")
        if (!out.contains("result=ok")) throw IOException("Übertragen fehlgeschlagen: $out")
    }
}
