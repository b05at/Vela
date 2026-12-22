package at.b05.vela.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Hält Symbole und Darstellung; Compose-State, damit Startbildschirm und Einstellungen sofort synchron sind. */
class Store(private val context: Context) {

    private val sp = context.getSharedPreferences("vela", Context.MODE_PRIVATE)

    var items by mutableStateOf(loadItems())
        private set

    var look by mutableStateOf(loadLook())
        private set

    private fun loadItems(): List<HomeItem> = runCatching {
        val arr = JSONArray(sp.getString("items", "[]"))
        (0 until arr.length()).map { HomeItem.fromJson(arr.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    private fun loadLook(): Look = runCatching {
        Look.fromJson(JSONObject(sp.getString("look", "{}") ?: "{}"))
    }.getOrDefault(Look())

    private fun saveItems(list: List<HomeItem>) {
        items = list
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        sp.edit().putString("items", arr.toString()).apply()
    }

    fun updateLook(transform: (Look) -> Look) {
        val old = look
        val new = transform(old)
        if (old.bgImage.isNotBlank() && old.bgImage != new.bgImage) Images.delete(old.bgImage)
        look = new
        sp.edit().putString("look", new.toJson().toString()).apply()
    }

    /** Komplette Liste ersetzen (Konfiguration vom Handy). Bilder entfernter Einträge werden gelöscht. */
    fun replaceItems(list: List<HomeItem>) {
        val keep = list.map { it.imagePath }.toSet()
        items.filter { it.imagePath.isNotBlank() && it.imagePath !in keep }.forEach { Images.delete(it.imagePath) }
        saveItems(list)
    }

    fun upsert(item: HomeItem) {
        val list = items.toMutableList()
        val idx = list.indexOfFirst { it.id == item.id }
        if (idx >= 0) {
            val old = list[idx]
            if (old.imagePath.isNotBlank() && old.imagePath != item.imagePath) Images.delete(old.imagePath)
            list[idx] = item
        } else {
            list.add(item)
        }
        saveItems(list)
    }

    fun remove(id: String) {
        val item = items.firstOrNull { it.id == id } ?: return
        if (item.imagePath.isNotBlank()) Images.delete(item.imagePath)
        saveItems(items.filterNot { it.id == id })
    }

    fun move(id: String, delta: Int) {
        val list = items.toMutableList()
        val idx = list.indexOfFirst { it.id == id }
        val target = idx + delta
        if (idx < 0 || target !in list.indices) return
        val moved = list.removeAt(idx)
        list.add(target, moved)
        saveItems(list)
    }

    /** Eintrag an die Position eines anderen Eintrags verschieben (Verschieben am TV). */
    fun moveTo(id: String, targetId: String) {
        val list = items.toMutableList()
        val from = list.indexOfFirst { it.id == id }
        val to = list.indexOfFirst { it.id == targetId }
        if (from < 0 || to < 0 || from == to) return
        val moved = list.removeAt(from)
        list.add(to, moved)
        saveItems(list)
    }

    /** Handy: Eintrag ins Dock legen oder herausnehmen (max. 5 im Dock). */
    fun setDock(id: String, on: Boolean): Boolean {
        if (on && items.count { it.dock } >= 5) return false
        val list = items.map { if (it.id == id) it.copy(dock = on) else it }
        saveItems(list)
        return true
    }

    fun hasApp(app: AppEntry): Boolean =
        items.any { it.type == ItemType.APP && it.packageName == app.packageName && it.className == app.className }

    fun toggleApp(app: AppEntry) {
        if (hasApp(app)) {
            items.filter { it.type == ItemType.APP && it.packageName == app.packageName && it.className == app.className }
                .forEach { remove(it.id) }
        } else {
            upsert(HomeItem(type = ItemType.APP, label = app.label, packageName = app.packageName, className = app.className))
        }
    }

    /** Beim allerersten Start: Telefon, Nachrichten, Kamera und Galerie vorbelegen, falls vorhanden. */
    fun seedIfFirstRun(ctx: Context) {
        // Vela TV im Apple-TV-Stil: dunkler Hintergrund, 5 Spalten (einmalig, auch für bestehende Installationen)
        if (at.b05.vela.BuildConfig.IS_TV && !sp.getBoolean("tv_style_v2", false)) {
            sp.edit().putBoolean("tv_style_v2", true).apply()
            updateLook {
                it.copy(
                    columns = 5,
                    bgColor = if (it.bgMode == "color") 0xFF161A22 else it.bgColor,
                    showLabels = true,
                )
            }
        }
        if (sp.getBoolean("seeded", false)) return
        sp.edit().putBoolean("seeded", true).apply()
        if (items.isNotEmpty()) return
        val apps = runCatching { Apps.defaultApps(ctx) }.getOrDefault(emptyList())
        saveItems(apps.map { HomeItem(type = ItemType.APP, label = it.label, packageName = it.packageName, className = it.className) })
    }
}
