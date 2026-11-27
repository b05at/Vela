package at.b05.vela.data

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.net.URL

/** Eine App, die einen Link öffnen kann. */
data class LinkTarget(
    val packageName: String,
    val label: String,
    val kind: Kind,
) {
    enum class Kind { DETECTED, GUESSED, BROWSER, CHOSEN }
}

data class PageMeta(val title: String?, val image: String?)

object Links {

    private val urlRegex = Regex("""(?i)\b([a-z][a-z0-9+.\-]{1,30}://[^\s<>"'“”„«»]+)""")
    private val bareHostRegex = Regex("""(?i)\b((?:www\.)?[a-z0-9\-]+(?:\.[a-z0-9\-]+)*\.[a-z]{2,}(?:/[^\s<>"'“”„«»]*)?)""")

    /** Liest den ersten Link (Web-Link, Deeplink oder intent://) aus einem geteilten oder eingefügten Text. */
    fun extract(text: String): String? {
        val t = text.trim()
        if (t.startsWith("intent:", ignoreCase = true)) return t.substringBefore(' ').trim()
        val m = urlRegex.find(t)?.value ?: bareHostRegex.find(t)?.value?.let { "https://$it" } ?: return null
        return m.trimEnd('.', ',', ')', ']', '!', '?', ';', ':')
    }

    private fun intentFor(uri: String): Intent {
        val i = if (uri.startsWith("intent:", ignoreCase = true)) {
            Intent.parseUri(uri, Intent.URI_INTENT_SCHEME)
        } else {
            Intent(Intent.ACTION_VIEW, Uri.parse(uri))
        }
        return i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    /** Öffnet den Link – bevorzugt in der gewählten App, sonst wie Android es entscheidet. */
    fun open(ctx: Context, uri: String, pkg: String): Boolean {
        val base = runCatching { intentFor(uri) }.getOrNull() ?: return false
        if (pkg.isNotBlank()) {
            try {
                ctx.startActivity(Intent(base).setPackage(pkg))
                return true
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
        try {
            ctx.startActivity(base)
            return true
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
        // Letzter Ausweg: wenigstens die Ziel-App starten
        if (pkg.isNotBlank()) {
            ctx.packageManager.getLaunchIntentForPackage(pkg)?.let {
                ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            }
        }
        return false
    }

    /** App, die Android ohne Auswahl für den Link nimmt (null = Auswahldialog / keine). */
    fun defaultHandler(ctx: Context, uri: String): String? = runCatching {
        val i = intentFor(uri)
        i.`package`?.let { return it }
        i.component?.packageName?.let { return it }
        val res = ctx.packageManager.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)
        res?.activityInfo?.packageName?.takeIf { it != "android" }
    }.getOrNull()

    private fun browserPackages(ctx: Context): Set<String> {
        val i = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com/")).addCategory(Intent.CATEGORY_BROWSABLE)
        return ctx.packageManager.queryIntentActivities(i, PackageManager.MATCH_ALL)
            .map { it.activityInfo.packageName }.toSet()
    }

    private val ignoredHostParts = setOf(
        "www", "m", "mobile", "app", "apps", "go", "web", "play", "com", "de", "at", "ch", "org", "net",
        "tv", "eu", "io", "co", "uk", "info", "html", "http", "https",
    )

    /**
     * Ermittelt, welche Apps den Link öffnen können:
     * erkannt = App hat sich für den Link registriert, vermutet = App-Paket passt zur Domain (z. B. „zdf“), dazu Browser.
     */
    fun targets(ctx: Context, uri: String): List<LinkTarget> {
        val pm = ctx.packageManager
        val result = mutableListOf<LinkTarget>()
        val intent = runCatching { intentFor(uri) }.getOrNull() ?: return emptyList()

        intent.`package`?.let { result += LinkTarget(it, Apps.appLabel(ctx, it), LinkTarget.Kind.DETECTED) }
        intent.component?.packageName?.let { result += LinkTarget(it, Apps.appLabel(ctx, it), LinkTarget.Kind.DETECTED) }

        val browsers = runCatching { browserPackages(ctx) }.getOrDefault(emptySet())
        val view = Intent(intent).addCategory(Intent.CATEGORY_BROWSABLE)
        val handlers = runCatching {
            pm.queryIntentActivities(view, PackageManager.MATCH_ALL).map { it.activityInfo.packageName }
        }.getOrDefault(emptyList()).distinct().filter { it != ctx.packageName }

        handlers.filter { it !in browsers }.forEach {
            result += LinkTarget(it, Apps.appLabel(ctx, it), LinkTarget.Kind.DETECTED)
        }

        // Vermutung über den Domainnamen (zdf.de -> com.zdf.android.mediathek)
        val host = runCatching { Uri.parse(uri).host }.getOrNull().orEmpty().lowercase()
        val scheme = runCatching { Uri.parse(uri).scheme }.getOrNull().orEmpty().lowercase()
        val words = (host.split('.', '-') + if (scheme !in setOf("http", "https", "intent")) listOf(scheme) else emptyList())
            .filter { it.length >= 3 && it !in ignoredHostParts }
        if (words.isNotEmpty()) {
            Apps.launchable(ctx).map { it.packageName }.distinct()
                .filter { p -> p !in browsers && words.any { w -> p.lowercase().split('.').any { it.contains(w) } } }
                .forEach { result += LinkTarget(it, Apps.appLabel(ctx, it), LinkTarget.Kind.GUESSED) }
        }

        handlers.filter { it in browsers }.forEach {
            result += LinkTarget(it, Apps.appLabel(ctx, it), LinkTarget.Kind.BROWSER)
        }
        return result.distinctBy { it.packageName }
    }

    // ---------- Seiteninfos (Titel + Vorschaubild) ----------

    suspend fun fetchMeta(url: String): PageMeta = withContext(Dispatchers.IO) {
        if (!url.startsWith("http", ignoreCase = true)) return@withContext PageMeta(null, null)
        runCatching {
            val req = Request.Builder().url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36")
                .header("Accept-Language", "de-AT,de;q=0.9,en;q=0.5")
                .build()
            Http.client.newCall(req).execute().use { r ->
                val body = r.body ?: return@use PageMeta(null, null)
                val source = body.source()
                source.request(768L * 1024)
                val html = source.buffer.readUtf8()
                val finalUrl = r.request.url.toString()
                val title = (meta(html, "og:title") ?: meta(html, "twitter:title") ?: titleTag(html))
                    ?.let { cleanTitle(unescape(it), Uri.parse(finalUrl).host.orEmpty()) }
                val image = (meta(html, "og:image") ?: meta(html, "og:image:url") ?: meta(html, "twitter:image"))
                    ?.let { unescape(it) }
                    ?.let { runCatching { URL(URL(finalUrl), it).toString() }.getOrNull() }
                PageMeta(title?.takeIf { it.isNotBlank() }, image)
            }
        }.getOrDefault(PageMeta(null, null))
    }

    private fun meta(html: String, key: String): String? {
        val k = Regex.escape(key)
        val a = Regex("""<meta[^>]+(?:property|name)\s*=\s*["']$k["'][^>]*?content\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
        val b = Regex("""<meta[^>]+content\s*=\s*["']([^"']*)["'][^>]*?(?:property|name)\s*=\s*["']$k["']""", RegexOption.IGNORE_CASE)
        return (a.find(html) ?: b.find(html))?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    private fun titleTag(html: String): String? =
        Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.get(1)?.trim()

    private fun unescape(s: String): String = s
        .replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&#x27;", "'")
        .replace("&apos;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&nbsp;", " ")
        .replace(Regex("&#(\\d+);")) { m -> m.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: m.value }

    /** „Die Rosenheim-Cops - ZDFmediathek“ -> „Die Rosenheim-Cops“ */
    private fun cleanTitle(title: String, host: String): String {
        val site = host.lowercase().split('.').filter { it.length >= 3 && it !in ignoredHostParts }
        var t = title.replace(Regex("\\s+"), " ").trim()
        for (sep in listOf(" | ", " - ", " – ", " — ", " · ")) {
            val idx = t.lastIndexOf(sep)
            if (idx > 0) {
                val tail = t.substring(idx + sep.length).lowercase()
                if (site.any { tail.contains(it) } || tail.contains("mediathek")) t = t.substring(0, idx).trim()
            }
        }
        return t
    }

    /** Namensvorschlag aus dem Link selbst, z. B. …/die-rosenheim-cops -> „Die Rosenheim Cops“. */
    fun nameFromUri(uri: String): String {
        val u = runCatching { Uri.parse(uri) }.getOrNull() ?: return ""
        val seg = u.pathSegments.lastOrNull { it.isNotBlank() && !it.all { c -> c.isDigit() } }
            ?.substringBeforeLast('.')
            ?.replace('-', ' ')?.replace('_', ' ')?.trim()
        if (!seg.isNullOrBlank() && seg.length in 2..40) {
            return seg.split(' ').filter { it.isNotBlank() }
                .joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
        }
        return u.host?.removePrefix("www.")?.substringBefore('.')?.replaceFirstChar { it.uppercase() } ?: ""
    }
}
