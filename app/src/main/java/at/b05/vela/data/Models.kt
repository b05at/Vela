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
) {
    fun toJson(): JSONObject = JSONObject().apply {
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
    val pin: String = "",
) {
    /** Sichtbare Symbole der Statusleiste in der gewählten Reihenfolge („vela“ ist immer dabei). */
    fun barItems(): List<String> {
        val order = barOrder.split(',').map { it.trim() }.filter { it in BAR_ITEMS }.distinct()
        val full = order + BAR_ITEMS.filter { it !in order }
        val hidden = barHidden.split(',').map { it.trim() }.toSet()
        return full.filter { it == "vela" || it !in hidden }
    }

    /** Alle Symbole in Reihenfolge (auch ausgeblendete) – für die Einstellungen. */
    fun barAll(): List<String> {
        val order = barOrder.split(',').map { it.trim() }.filter { it in BAR_ITEMS }.distinct()
        return order + BAR_ITEMS.filter { it !in order }
    }

    fun barIsHidden(key: String) = key != "vela" && barHidden.split(',').map { it.trim() }.contains(key)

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
        put("pin", pin)
    }

    companion object {
        /** inputs = Eingänge, network = WLAN/Ethernet, sleep = Schlaf-Timer, settings = Android-Einstellungen, vela = Vela-Einstellungen */
        val BAR_ITEMS = listOf("inputs", "network", "sleep", "settings", "vela")
        const val DEFAULT_BAR = "inputs,network,sleep,settings,vela"

        fun barLabel(key: String) = when (key) {
            "inputs" -> "Eingänge"
            "network" -> "Netzwerk"
            "sleep" -> "Schlaf-Timer"
            "settings" -> "Einstellungen"
            else -> "Vela"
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
            pin = o.optString("pin"),
        )
    }
}
