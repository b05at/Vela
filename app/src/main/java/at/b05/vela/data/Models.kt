package at.b05.vela.data

import org.json.JSONObject
import java.util.UUID

enum class ItemType { APP, LINK }

/** DEFAULT = Symbol der Ziel-App, SYMBOL = eingebautes Symbol, IMAGE = Bilddatei (Vorschaubild oder eigenes Bild). */
enum class IconMode { DEFAULT, SYMBOL, IMAGE }

/** Ein Symbol am Startbildschirm: entweder eine App oder ein Sprung-Link (Deeplink) in eine App. */
data class HomeItem(
    val id: String = UUID.randomUUID().toString(),
    val type: ItemType,
    val label: String,
    /** APP: Paket der App. LINK: Ziel-App ("" = Android entscheidet). */
    val packageName: String = "",
    /** APP: Start-Activity. */
    val className: String = "",
    /** LINK: Web-Link, Deeplink (z. B. zdf://…) oder intent://-URI. */
    val uri: String = "",
    val iconMode: IconMode = IconMode.DEFAULT,
    val symbol: String = "",
    val color: Long = 0xFF1565C0,
    val imagePath: String = "",
    /** Handy: liegt im Dock unten statt im Raster. */
    val dock: Boolean = false,
    /** Herkunft des Bildes (Vorschaubild aus dem Netz, von Vela Setup gesetzt) – Vela lädt es selbst. */
    val imageUrl: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("dock", dock)
        put("imageUrl", imageUrl)
        put("id", id)
        put("type", type.name)
        put("label", label)
        put("pkg", packageName)
        put("cls", className)
        put("uri", uri)
        put("iconMode", iconMode.name)
        put("symbol", symbol)
        put("color", color)
        put("image", imagePath)
    }

    companion object {
        fun fromJson(o: JSONObject): HomeItem = HomeItem(
            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
            type = runCatching { ItemType.valueOf(o.optString("type")) }.getOrDefault(ItemType.APP),
            label = o.optString("label"),
            packageName = o.optString("pkg"),
            className = o.optString("cls"),
            uri = o.optString("uri"),
            iconMode = runCatching { IconMode.valueOf(o.optString("iconMode")) }.getOrDefault(IconMode.DEFAULT),
            symbol = o.optString("symbol"),
            color = o.optLong("color", 0xFF1565C0),
            imagePath = o.optString("image"),
            dock = o.optBoolean("dock", false),
            imageUrl = o.optString("imageUrl"),
        )
    }
}

/** Darstellung des Startbildschirms. */
data class Look(
    val columns: Int = 2,
    val iconScale: Float = 1f,
    val textScale: Float = 1f,
    val showClock: Boolean = true,
    val showDate: Boolean = true,
    val showLabels: Boolean = true,
    val bgColor: Long = 0xFFE3F2FD,
    val bgImage: String = "",
    val bgDim: Float = 0.15f,
    /** "color", "image" oder "system" (Hintergrundbild des Systems) */
    val bgMode: String = "color",
    /** "light", "color" (Farbton passend zum Symbol) oder "glass" */
    val tileStyle: String = "color",
    /** Statusleiste (TV): Reihenfolge der Symbole und ausgeblendete Symbole, jeweils kommagetrennt. */
    val barOrder: String = DEFAULT_BAR,
    val barHidden: String = "",
    /** Handy: Doppeltipp auf freie Fläche schaltet den Bildschirm aus. */
    val doubleTapLock: Boolean = false,
    /** Handy: Dock unten anzeigen. */
    val dockEnabled: Boolean = true,
    /** Handy: Einstellungen per langem Druck auf „clock“ (Uhr) oder „dock“. */
    val settingsVia: String = "clock",
    /** Handy: App-Übersicht (Wischen nach oben / Knopf im Dock). */
    val drawerEnabled: Boolean = false,
    /** Tablets: Taskleiste/Navigationsleiste des Systems am Startbildschirm ausblenden (Wischen holt sie zurück). */
    val hideTaskbar: Boolean = true,
    val pin: String = "",
) {
    /** Sichtbare Symbole der Statusleiste in der gewählten Reihenfolge („settings“ ist immer dabei). */
    fun barItems(): List<String> {
        val hidden = barHidden.split(',').map { it.trim() }.toSet()
        return barAll().filter { it == "settings" || it !in hidden }
    }

    /** Alle Symbole in Reihenfolge (auch ausgeblendete); neue Symbole kommen an ihre Standardposition. */
    fun barAll(): List<String> {
        val list = barOrder.split(',').map { it.trim() }.filter { it in BAR_ITEMS }.distinct().toMutableList()
        BAR_ITEMS.forEachIndexed { i, key -> if (key !in list) list.add(minOf(i, list.size), key) }
        return list
    }

    fun barIsHidden(key: String) = key != "settings" && barHidden.split(',').map { it.trim() }.contains(key)

    fun toJson(): JSONObject = JSONObject().apply {
        put("columns", columns)
        put("iconScale", iconScale.toDouble())
        put("textScale", textScale.toDouble())
        put("showClock", showClock)
        put("showDate", showDate)
        put("showLabels", showLabels)
        put("bgColor", bgColor)
        put("bgImage", bgImage)
        put("bgDim", bgDim.toDouble())
        put("bgMode", bgMode)
        put("tileStyle", tileStyle)
        put("barOrder", barOrder)
        put("barHidden", barHidden)
        put("doubleTapLock", doubleTapLock)
        put("dockEnabled", dockEnabled)
        put("settingsVia", settingsVia)
        put("drawerEnabled", drawerEnabled)
        put("hideTaskbar", hideTaskbar)
        put("pin", pin)
    }

    companion object {
        /**
         * inputs = Eingänge, network = WLAN/Ethernet, adblock = Werbeblocker, sleep = Schlaf-Timer,
         * settings = Android-Einstellungen (langer Druck: Vela-Einstellungen)
         */
        val BAR_ITEMS = listOf("inputs", "network", "adblock", "sleep", "settings")
        const val DEFAULT_BAR = "inputs,network,adblock,sleep,settings"

        fun barLabel(key: String) = when (key) {
            "inputs" -> "Eingänge"
            "network" -> "Netzwerk"
            "adblock" -> "Werbeblocker (AdGuard DNS)"
            "sleep" -> "Schlaf-Timer"
            else -> "Einstellungen (lang drücken: Vela)"
        }

        fun fromJson(o: JSONObject): Look = Look(
            columns = o.optInt("columns", 2).coerceIn(1, 4),
            iconScale = o.optDouble("iconScale", 1.0).toFloat(),
            textScale = o.optDouble("textScale", 1.0).toFloat(),
            showClock = o.optBoolean("showClock", true),
            showDate = o.optBoolean("showDate", true),
            showLabels = o.optBoolean("showLabels", true),
            bgColor = o.optLong("bgColor", 0xFFE3F2FD),
            bgImage = o.optString("bgImage"),
            bgDim = o.optDouble("bgDim", 0.15).toFloat(),
            bgMode = o.optString("bgMode").ifBlank { if (o.optString("bgImage").isNotBlank()) "image" else "color" },
            tileStyle = o.optString("tileStyle").ifBlank { "color" },
            barOrder = o.optString("barOrder").ifBlank { DEFAULT_BAR },
            barHidden = o.optString("barHidden"),
            doubleTapLock = o.optBoolean("doubleTapLock", false),
            dockEnabled = o.optBoolean("dockEnabled", true),
            settingsVia = o.optString("settingsVia").ifBlank { "clock" },
            drawerEnabled = o.optBoolean("drawerEnabled", false),
            hideTaskbar = o.optBoolean("hideTaskbar", true),
            pin = o.optString("pin"),
        )
    }
}
