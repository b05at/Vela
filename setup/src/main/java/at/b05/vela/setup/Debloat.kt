package at.b05.vela.setup

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Ein Eintrag einer Debloat-Liste. [recommended] = in der Liste aktiv, sonst nur als Kommentar (optional). */
data class DebloatEntry(val pkg: String, val note: String, val recommended: Boolean)

/**
 * Debloat-Listen aus dem Projekt cleanyourtv (MIT-Lizenz, github.com/gathin23/cleanyourtv):
 * pro TV-Modell eine examples/<modell>/debloat.txt mit Paketen, die gefahrlos deaktiviert werden können.
 */
object Debloat {

    private const val REPO = "gathin23/cleanyourtv"
    private val http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()

    private fun get(url: String, accept: String): String =
        http.newCall(Request.Builder().url(url).header("Accept", accept).header("User-Agent", "Vela-Setup").build())
            .execute().use { r ->
                if (!r.isSuccessful) throw IOException("cleanyourtv: HTTP ${r.code}")
                r.body!!.string()
            }

    /** Alle Modell-Ordner. */
    fun models(): List<String> {
        val arr = JSONArray(get("https://api.github.com/repos/$REPO/contents/examples", "application/vnd.github+json"))
        return (0 until arr.length()).map { arr.getJSONObject(it) }
            .filter { it.optString("type") == "dir" }
            .map { it.getString("name") }
            .sorted()
    }

    /** Lädt und liest die Liste eines Modells. */
    fun load(model: String): List<DebloatEntry> =
        parse(get("https://api.github.com/repos/$REPO/contents/examples/$model/debloat.txt", "application/vnd.github.raw"))

    private val pkgRegex = Regex("""^([a-zA-Z][\w]*(?:\.[\w]+)+)\s*(?:#\s*(.*))?$""")

    fun parse(text: String): List<DebloatEntry> {
        val out = LinkedHashMap<String, DebloatEntry>()
        text.lines().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty()) return@forEach
            if (line.startsWith("#")) {
                // auskommentierte Pakete = optional (in der Liste behalten)
                val m = pkgRegex.find(line.removePrefix("#").trim()) ?: return@forEach
                val pkg = m.groupValues[1]
                if (pkg.count { it == '.' } >= 2 && pkg !in out) out[pkg] = DebloatEntry(pkg, m.groupValues[2].trim(), false)
            } else {
                val m = pkgRegex.find(line) ?: return@forEach
                out[m.groupValues[1]] = DebloatEntry(m.groupValues[1], m.groupValues[2].trim(), true)
            }
        }
        return out.values.toList()
    }

    /** Wählt den wahrscheinlich passenden Modell-Ordner (Gerätename, Modell, Hersteller). */
    fun bestMatch(models: List<String>, device: String, model: String, manufacturer: String): String? {
        val words = (listOf(device) + model.split(' ', '-', '_') + manufacturer)
            .map { it.lowercase().trim() }.filter { it.length >= 3 }.toSet()
        if (words.isEmpty()) return null
        return models.map { m -> m to words.count { w -> m.contains(w) } + if (device.isNotBlank() && m.contains(device.lowercase())) 3 else 0 }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }?.first
    }
}
