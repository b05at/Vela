package at.b05.vela

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import at.b05.vela.data.Images
import java.io.File
import java.io.FileNotFoundException
import android.os.Handler
import android.os.Looper
import android.util.Base64
import androidx.compose.ui.graphics.asAndroidBitmap
import at.b05.vela.data.Apps
import at.b05.vela.data.HomeItem
import at.b05.vela.data.Look
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Schnittstelle für „Vela Setup“ am Handy (über ADB). Nur die Shell (ADB) darf zugreifen:
 * der Provider verlangt android.permission.DUMP, die normale Apps nicht bekommen.
 *
 *  content query --uri content://<appId>.config/config   -> Spalte b64 = Base64(JSON {items, look})
 *  content query --uri content://<appId>.config/apps     -> Spalte b64 = Base64(JSON [{pkg, cls, label, icon}])
 *  content query --uri content://<appId>.config/packages -> Spalte b64 = Base64(JSON [{pkg, label, system, enabled}])
 *  content call  --uri content://<appId>.config --method set --arg <Base64(JSON)>
 *  content call  --uri content://<appId>.config --method clearBackground
 *  content write --uri content://<appId>.config/background < bild.jpg
 */
class ConfigProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    private fun b64(s: String) = Base64.encodeToString(s.toByteArray(), Base64.NO_WRAP)

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor {
        val c = MatrixCursor(arrayOf("b64"))
        when (uri.lastPathSegment) {
            "config" -> c.addRow(arrayOf(b64(exportConfig().toString())))
            "apps" -> c.addRow(arrayOf(b64(exportApps().toString())))
            "packages" -> c.addRow(arrayOf(b64(exportPackages().toString())))
        }
        return c
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val out = Bundle()
        if (method == "clearBackground") {
            onMain { VelaApp.store.updateLook { it.copy(bgImage = "", bgMode = if (it.bgMode == "image") "color" else it.bgMode) } }
            out.putString("result", "ok")
        }
        if (method == "set" && arg != null) {
            val ok = runCatching { importConfig(JSONObject(String(Base64.decode(arg, Base64.DEFAULT)))) }.isSuccess
            out.putString("result", if (ok) "ok" else "error")
        }
        return out
    }

    private fun exportConfig(): JSONObject {
        val store = VelaApp.store
        val items = JSONArray()
        store.items.forEach { items.put(it.toJson()) }
        return JSONObject().put("items", items).put("look", store.look.toJson())
    }

    private fun exportApps(): JSONArray {
        val ctx = context!!
        val arr = JSONArray()
        Apps.launchable(ctx).forEach { app ->
            val icon = Apps.appIcon(ctx, app.packageName, app.className)?.image?.let { img ->
                val bmp = Bitmap.createScaledBitmap(img.asAndroidBitmap(), 96, 96, true)
                val bos = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
                Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
            }
            arr.put(
                JSONObject().put("pkg", app.packageName).put("cls", app.className)
                    .put("label", app.label).put("icon", icon ?: "")
            )
        }
        return arr
    }

    /** Alle installierten Pakete mit Namen (für die Debloat-Liste in Vela Setup). */
    private fun exportPackages(): JSONArray {
        val pm = context!!.packageManager
        val arr = JSONArray()
        @Suppress("DEPRECATION")
        pm.getInstalledApplications(PackageManager.MATCH_DISABLED_COMPONENTS or PackageManager.MATCH_DISABLED_UNTIL_USED_COMPONENTS)
            .forEach { ai ->
                arr.put(
                    JSONObject()
                        .put("pkg", ai.packageName)
                        .put("label", runCatching { ai.loadLabel(pm).toString() }.getOrDefault(ai.packageName))
                        .put("system", (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0)
                        .put("enabled", ai.enabled)
                )
            }
        return arr
    }

    /** Übernimmt Symbole und Darstellung auf dem Hauptthread (Compose-State). */
    private fun importConfig(o: JSONObject) {
        val store = VelaApp.store
        val iconDir = File(context!!.filesDir, "icons").canonicalPath + File.separator
        val items = o.optJSONArray("items")?.let { arr ->
            (0 until arr.length()).map { HomeItem.fromJson(arr.getJSONObject(it)) }.map { item ->
                // Bildpfade kommen von außen: nur Dateien im eigenen icons-Ordner zulassen
                val path = item.imagePath
                if (path.isBlank() || runCatching { File(path).canonicalPath.startsWith(iconDir) }.getOrDefault(false)) item
                else item.copy(imagePath = "")
            }
        }
        val look = o.optJSONObject("look")?.let { Look.fromJson(it) }
        val done = CountDownLatch(1)
        Handler(Looper.getMainLooper()).post {
            try {
                if (items != null) store.replaceItems(items)
                if (items != null) fetchMissingImages(items)
                // Bilder liegen nur am Gerät selbst – vorhandenes Hintergrundbild behalten
                if (look != null) store.updateLook { old ->
                    look.copy(
                        bgImage = old.bgImage,
                        bgMode = if (look.bgMode == "image" && old.bgImage.isBlank()) "color" else look.bgMode,
                    )
                }
            } finally {
                done.countDown()
            }
        }
        done.await(5, TimeUnit.SECONDS)
    }

    /**
     * Hintergrundbild vom Handy empfangen:
     *  content write --uri content://<appId>.config/background < bild.jpg
     * Nach dem Schließen wird das Bild verkleinert gespeichert und als Hintergrund gesetzt.
     */
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (uri.lastPathSegment != "background" || !mode.contains('w')) throw FileNotFoundException(uri.toString())
        val ctx = context!!
        val tmp = File(ctx.cacheDir, "incoming-background")
        return ParcelFileDescriptor.open(
            tmp,
            ParcelFileDescriptor.MODE_WRITE_ONLY or ParcelFileDescriptor.MODE_CREATE or ParcelFileDescriptor.MODE_TRUNCATE,
            Handler(Looper.getMainLooper()),
        ) { error ->
            if (error == null && tmp.length() > 0) {
                Thread {
                    val path = Images.importUri(ctx, Uri.fromFile(tmp), "bg", 2560, jpeg = true)
                    tmp.delete()
                    if (path != null) onMain { VelaApp.store.updateLook { it.copy(bgImage = path, bgMode = "image") } }
                }.start()
            } else tmp.delete()
        }
    }

    /** Vorschaubilder, die Vela Setup nur als Adresse geschickt hat, selbst herunterladen. */
    private fun fetchMissingImages(items: List<HomeItem>) {
        val ctx = context ?: return
        val todo = items.filter {
            it.iconMode == at.b05.vela.data.IconMode.IMAGE && it.imageUrl.isNotBlank() &&
                (it.imagePath.isBlank() || !File(it.imagePath).exists())
        }
        if (todo.isEmpty()) return
        Thread {
            todo.forEach { item ->
                val path = runCatching {
                    val req = okhttp3.Request.Builder().url(item.imageUrl).header("User-Agent", "Vela").build()
                    val bytes = at.b05.vela.data.Http.client.newCall(req).execute().use { r -> if (r.isSuccessful) r.body?.bytes() else null }
                    bytes?.let { Images.importBytes(ctx, it, "icons", 512) }
                }.getOrNull()
                if (path != null) onMain {
                    VelaApp.store.items.firstOrNull { it.id == item.id }?.let { cur -> VelaApp.store.upsert(cur.copy(imagePath = path)) }
                }
            }
        }.start()
    }

    private fun onMain(block: () -> Unit) {
        val done = CountDownLatch(1)
        Handler(Looper.getMainLooper()).post {
            try { block() } finally { done.countDown() }
        }
        if (Looper.myLooper() != Looper.getMainLooper()) done.await(5, TimeUnit.SECONDS)
    }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
