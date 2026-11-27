package at.b05.vela.data

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.palette.graphics.Palette
import at.b05.vela.BuildConfig

data class AppEntry(val packageName: String, val className: String, val label: String)

/** Einheitlich aufbereitetes App-Symbol mit passender Akzentfarbe (für farbige Kacheln). */
data class AppIcon(val image: ImageBitmap, val accent: Int?)

object Apps {

    private const val ICON_PX = 288
    private val iconCache = HashMap<String, AppIcon?>()
    private val bannerCache = HashMap<String, ImageBitmap?>()

    fun launchable(ctx: Context): List<AppEntry> {
        val pm = ctx.packageManager
        val categories = if (BuildConfig.IS_TV) {
            listOf(Intent.CATEGORY_LEANBACK_LAUNCHER, Intent.CATEGORY_LAUNCHER)
        } else listOf(Intent.CATEGORY_LAUNCHER)
        val all = categories.flatMap { cat ->
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(cat), 0)
        }
        val list = all
            .filter { it.activityInfo.packageName != ctx.packageName }
            .map { AppEntry(it.activityInfo.packageName, it.activityInfo.name, it.loadLabel(pm).toString()) }
        // Auf dem TV pro App nur einen Eintrag (der Leanback-Eintrag kommt zuerst)
        val distinct = if (BuildConfig.IS_TV) list.distinctBy { it.packageName }
        else list.distinctBy { it.packageName + "/" + it.className }
        return distinct.sortedBy { it.label.lowercase() }
    }

    fun isInstalled(ctx: Context, pkg: String): Boolean = try {
        @Suppress("DEPRECATION")
        ctx.packageManager.getPackageInfo(pkg, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    /** Symbole, deren App deinstalliert wurde, werden am Startbildschirm ausgeblendet. */
    fun isAvailable(ctx: Context, item: HomeItem): Boolean = when (item.type) {
        ItemType.APP -> isInstalled(ctx, item.packageName)
        ItemType.LINK -> item.packageName.isBlank() || item.packageName == Links.BROWSER || isInstalled(ctx, item.packageName)
    }

    fun appLabel(ctx: Context, pkg: String): String = try {
        val pm = ctx.packageManager
        @Suppress("DEPRECATION")
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Exception) {
        pkg
    }

    /**
     * Bringt jedes Symbol in dieselbe Form: Adaptive Icons werden als abgerundetes Quadrat gezeichnet
     * (ohne die vom Hersteller unterschiedlich geformte Maske), alte Symbole kommen auf einen hellen Untergrund.
     */
    private fun normalize(src: Drawable): Bitmap {
        val s = ICON_PX
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val r = s * 0.26f
        val shape = Path().apply { addRoundRect(RectF(0f, 0f, s.toFloat(), s.toFloat()), r, r, Path.Direction.CW) }
        val d = src.mutate()
        if (d is AdaptiveIconDrawable) {
            c.clipPath(shape)
            // Ebenen sind 108dp groß, sichtbar sind die mittleren 72dp -> 1,5-fache Fläche zeichnen
            val inset = s / 4
            listOf(d.background, d.foreground).forEach { layer ->
                layer?.setBounds(-inset, -inset, s + inset, s + inset)
                layer?.draw(c)
            }
        } else {
            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF4F6F9.toInt() }
            c.drawPath(shape, bg)
            val pad = (s * 0.13f).toInt()
            val iw = d.intrinsicWidth.takeIf { it > 0 } ?: s
            val ih = d.intrinsicHeight.takeIf { it > 0 } ?: s
            val avail = s - 2 * pad
            val scale = minOf(avail.toFloat() / iw, avail.toFloat() / ih)
            val w = (iw * scale).toInt()
            val h = (ih * scale).toInt()
            val l = (s - w) / 2
            val t = (s - h) / 2
            c.save()
            c.clipPath(shape)
            d.setBounds(l, t, l + w, t + h)
            d.draw(c)
            c.restore()
        }
        return bmp
    }

    /** Kräftige, aber nicht grelle Akzentfarbe aus einem Bild. */
    fun accentOf(bmp: Bitmap): Int? = runCatching {
        val p = Palette.from(bmp).maximumColorCount(16).generate()
        val sw = p.vibrantSwatch ?: p.dominantSwatch ?: p.mutedSwatch
        sw?.rgb
    }.getOrNull()

    fun appIcon(ctx: Context, pkg: String, cls: String = ""): AppIcon? {
        val key = "$pkg/$cls"
        synchronized(iconCache) { if (iconCache.containsKey(key)) return iconCache[key] }
        val pm = ctx.packageManager
        val icon = runCatching {
            val d = if (cls.isNotBlank()) {
                runCatching { pm.getActivityIcon(ComponentName(pkg, cls)) }.getOrElse { pm.getApplicationIcon(pkg) }
            } else pm.getApplicationIcon(pkg)
            val bmp = normalize(d)
            AppIcon(bmp.asImageBitmap(), accentOf(bmp))
        }.getOrNull()
        synchronized(iconCache) { iconCache[key] = icon }
        return icon
    }

    fun peekIcon(pkg: String, cls: String = ""): AppIcon? = synchronized(iconCache) { iconCache["$pkg/$cls"] }

    /** TV-Banner (16:9) einer App, falls vorhanden. */
    fun banner(ctx: Context, pkg: String, cls: String = ""): ImageBitmap? {
        val key = "$pkg/$cls"
        synchronized(bannerCache) { if (bannerCache.containsKey(key)) return bannerCache[key] }
        val pm = ctx.packageManager
        val img = runCatching {
            val d = (if (cls.isNotBlank()) runCatching { pm.getActivityBanner(ComponentName(pkg, cls)) }.getOrNull() else null)
                ?: pm.getApplicationBanner(pkg)
            d?.toBitmap(480, 270)?.asImageBitmap()
        }.getOrNull()
        synchronized(bannerCache) { bannerCache[key] = img }
        return img
    }

    fun clearIconCache() {
        synchronized(iconCache) { iconCache.clear() }
        synchronized(bannerCache) { bannerCache.clear() }
    }

    /** Paket, dessen Symbol ein Eintrag standardmäßig zeigt. */
    fun iconPackage(ctx: Context, item: HomeItem): String = when (item.type) {
        ItemType.APP -> item.packageName
        ItemType.LINK -> when (item.packageName) {
            Links.BROWSER -> Links.defaultBrowser(ctx) ?: ""
            "" -> Links.defaultHandler(ctx, item.uri) ?: ""
            else -> item.packageName
        }
    }

    /** Standard-Symbol eines Eintrags: App-Symbol bzw. Symbol der App, die den Link öffnet. */
    fun defaultIcon(ctx: Context, item: HomeItem): AppIcon? {
        val pkg = iconPackage(ctx, item)
        if (pkg.isBlank()) return null
        return appIcon(ctx, pkg, if (item.type == ItemType.APP) item.className else "")
    }

    fun launch(ctx: Context, item: HomeItem): Boolean = try {
        when (item.type) {
            ItemType.APP -> launchApp(ctx, item.packageName, item.className)
            ItemType.LINK -> Links.open(ctx, item.uri, item.packageName, tabId = "${ctx.packageName}.${item.id}")
        }
    } catch (_: Exception) {
        false
    }

    fun launchApp(ctx: Context, pkg: String, cls: String): Boolean {
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        if (cls.isNotBlank()) {
            try {
                ctx.startActivity(Intent(Intent.ACTION_MAIN).setComponent(ComponentName(pkg, cls)).addFlags(flags))
                return true
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
        val pm = ctx.packageManager
        val launch = (if (BuildConfig.IS_TV) pm.getLeanbackLaunchIntentForPackage(pkg) else null)
            ?: pm.getLaunchIntentForPackage(pkg)
            ?: pm.getLeanbackLaunchIntentForPackage(pkg)
            ?: return false
        ctx.startActivity(launch.addFlags(flags))
        return true
    }

    fun isDefaultHome(ctx: Context): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val res = ctx.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return res?.activityInfo?.packageName == ctx.packageName
    }

    /** Telefon, Nachrichten, Kamera, Galerie – sofern eindeutig als Standard-App erkennbar. */
    fun defaultApps(ctx: Context): List<AppEntry> {
        if (BuildConfig.IS_TV) return emptyList()
        val pm = ctx.packageManager
        val all = launchable(ctx)
        val intents = listOf(
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:")),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING),
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
            Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY),
        )
        return intents.mapNotNull { i ->
            runCatching { pm.resolveActivity(i, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName }.getOrNull()
        }
            .filter { it != "android" }
            .distinct()
            .mapNotNull { p -> all.firstOrNull { it.packageName == p } }
    }
}
