package at.b05.vela.setup

import android.net.Uri
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URL
import java.util.concurrent.TimeUnit

data class PageInfo(val title: String?, val image: String?)

/** Link auslesen und Seiteninfos (Titel, Vorschaubild) holen – wie der Assistent in Vela selbst. */
object LinkTools {

    private val http = OkHttpClient.Builder().connectTimeout(10, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()
    private val urlRegex = Regex("""(?i)\b([a-z][a-z0-9+.\-]{1,30}://[^\s<>"'“”„«»]+)""")
    private val bareHost = Regex("""(?i)\b((?:www\.)?[a-z0-9\-]+(?:\.[a-z0-9\-]+)*\.[a-z]{2,}(?:/[^\s<>"'“”„«»]*)?)""")
    private val ignored = setOf("www", "m", "mobile", "app", "apps", "go", "web", "play", "com", "de", "at", "ch", "org", "net", "tv", "eu", "io", "co")

    fun extract(text: String): String? {
        val t = text.trim()
        if (t.startsWith("intent:", true)) return t.substringBefore(' ')
        val m = urlRegex.find(t)?.value ?: bareHost.find(t)?.value?.let { "https://$it" } ?: return null
        return m.trimEnd('.', ',', ')', ']', '!', '?', ';', ':')
    }

    /** Wörter aus der Domain, z. B. zdf.de -> [zdf] – um die passende App am Fernseher vorzuschlagen. */
    fun hostWords(uri: String): List<String> {
        val u = runCatching { Uri.parse(uri) }.getOrNull() ?: return emptyList()
        val words = u.host.orEmpty().lowercase().split('.', '-') +
            (u.scheme?.lowercase()?.takeIf { it !in setOf("http", "https", "intent") }?.let { listOf(it) } ?: emptyList())
        return words.filter { it.length >= 3 && it !in ignored }
    }

    fun nameFromUri(uri: String): String {
        val u = runCatching { Uri.parse(uri) }.getOrNull() ?: return ""
        val seg = u.pathSegments.lastOrNull { it.isNotBlank() && !it.all { c -> c.isDigit() } }
            ?.substringBeforeLast('.')?.replace('-', ' ')?.replace('_', ' ')?.trim()
        if (!seg.isNullOrBlank() && seg.length in 2..40) {
            return seg.split(' ').filter { it.isNotBlank() }.joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
        }
        return u.host?.removePrefix("www.")?.substringBefore('.')?.replaceFirstChar { it.uppercase() } ?: ""
    }

    /** Blockierend – im Hintergrund aufrufen. */
    fun fetchInfo(url: String): PageInfo = runCatching {
        if (!url.startsWith("http", true)) return PageInfo(null, null)
        val req = Request.Builder().url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36")
            .header("Accept-Language", "de-AT,de;q=0.9").build()
        http.newCall(req).execute().use { r ->
            val src = r.body?.source() ?: return PageInfo(null, null)
            src.request(768L * 1024)
            val html = src.buffer.readUtf8()
            val final = r.request.url.toString()
            val host = Uri.parse(final).host.orEmpty()
            val title = (meta(html, "og:title") ?: meta(html, "twitter:title")
                ?: Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(html)?.groupValues?.get(1))
                ?.let { clean(unescape(it), host) }
            val img = (meta(html, "og:image") ?: meta(html, "twitter:image"))?.let { unescape(it) }
                ?.let { runCatching { URL(URL(final), it).toString() }.getOrNull() }
            PageInfo(title?.takeIf { it.isNotBlank() }, img)
        }
    }.getOrDefault(PageInfo(null, null))

    private fun meta(html: String, key: String): String? {
        val k = Regex.escape(key)
        val a = Regex("""<meta[^>]+(?:property|name)\s*=\s*["']$k["'][^>]*?content\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
        val b = Regex("""<meta[^>]+content\s*=\s*["']([^"']*)["'][^>]*?(?:property|name)\s*=\s*["']$k["']""", RegexOption.IGNORE_CASE)
        return (a.find(html) ?: b.find(html))?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun unescape(s: String) = s.replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'")
        .replace("&#x27;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")

    private fun clean(title: String, host: String): String {
        val site = host.lowercase().split('.').filter { it.length >= 3 && it !in ignored }
        var t = title.replace(Regex("\\s+"), " ").trim()
        for (sep in listOf(" | ", " - ", " – ", " — ", " · ")) {
            val i = t.lastIndexOf(sep)
            if (i > 0) {
                val tail = t.substring(i + sep.length).lowercase()
                if (site.any { tail.contains(it) } || tail.contains("mediathek")) t = t.substring(0, i).trim()
            }
        }
        return t
    }
}
