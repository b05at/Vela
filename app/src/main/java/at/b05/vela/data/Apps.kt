package at.b05.vela.data

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

data class AppEntry(val packageName: String, val className: String, val label: String)

object Apps {

    private val iconCache = HashMap<String, ImageBitmap?>()

    fun launchable(ctx: Context): List<AppEntry> {
        val pm = ctx.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        return pm.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != ctx.packageName }
            .map { AppEntry(it.activityInfo.packageName, it.activityInfo.name, it.loadLabel(pm).toString()) }
            .distinctBy { it.packageName + "/" + it.className }
            .sortedBy { it.label.lowercase() }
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
        ItemType.LINK -> item.packageName.isBlank() || isInstalled(ctx, item.packageName)
    }

    fun appLabel(ctx: Context, pkg: String): String = try {
        val pm = ctx.packageManager
        @Suppress("DEPRECATION")
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    } catch (_: Exception) {
        pkg
    }

    private fun Drawable.toImage(): ImageBitmap = toBitmap(192, 192).asImageBitmap()

    fun appIcon(ctx: Context, pkg: String, cls: String = ""): ImageBitmap? {
        val key = "$pkg/$cls"
        synchronized(iconCache) { if (iconCache.containsKey(key)) return iconCache[key] }
        val pm = ctx.packageManager
        val img = runCatching {
            val d = if (cls.isNotBlank()) {
                runCatching { pm.getActivityIcon(ComponentName(pkg, cls)) }.getOrElse { pm.getApplicationIcon(pkg) }
            } else pm.getApplicationIcon(pkg)
            d.toImage()
        }.getOrNull()
        synchronized(iconCache) { iconCache[key] = img }
        return img
    }

    fun peekIcon(pkg: String, cls: String = ""): ImageBitmap? = synchronized(iconCache) { iconCache["$pkg/$cls"] }

    fun clearIconCache()= synchronized(iconCache) { iconCache.clear() }

    /** Standard-Symbol eines Eintrags: App-Symbol bzw. Symbol der App, die den Link öffnet. */
    fun defaultIcon(ctx: Context, item: HomeItem): ImageBitmap? = when (item.type) {
        ItemType.APP -> appIcon(ctx, item.packageName, item.className)
        ItemType.LINK -> {
            val pkg = item.packageName.ifBlank { Links.defaultHandler(ctx, item.uri) ?: "" }
            if (pkg.isBlank()) null else appIcon(ctx, pkg)
        }
    }

    fun launch(ctx: Context, item: HomeItem): Boolean = try {
        when (item.type) {
            ItemType.APP -> launchApp(ctx, item.packageName, item.className)
            ItemType.LINK -> Links.open(ctx, item.uri, item.packageName)
        }
    } catch (_: Exception) {
        false
    }

    fun launchApp(ctx: Context, pkg: String, cls: String): Boolean {
        val flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        if (cls.isNotBlank()) {
            try {
                ctx.startActivity(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                        .setComponent(ComponentName(pkg, cls)).addFlags(flags)
                )
                return true
            } catch (_: ActivityNotFoundException) {
            } catch (_: SecurityException) {
            }
        }
        val launch = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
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
