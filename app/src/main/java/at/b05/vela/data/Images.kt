package at.b05.vela.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.nio.ByteBuffer
import java.util.UUID

/** Bilder (Symbole, Hintergrund) werden verkleinert in den App-Speicher kopiert. */
object Images {

    private val cache = HashMap<String, ImageBitmap?>()

    private fun dir(ctx: Context, sub: String) = File(ctx.filesDir, sub).apply { mkdirs() }

    private fun decode(source: ImageDecoder.Source, maxPx: Int): Bitmap =
        ImageDecoder.decodeBitmap(source, ImageDecoder.OnHeaderDecodedListener { decoder, info, _ ->
            val w = info.size.width
            val h = info.size.height
            val scale = minOf(1f, maxPx.toFloat() / maxOf(w, h).coerceAtLeast(1))
            if (scale < 1f) {
                decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
            }
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        })

    private fun save(ctx: Context, bmp: Bitmap, sub: String, jpeg: Boolean): File {
        val f = File(dir(ctx, sub), UUID.randomUUID().toString() + if (jpeg) ".jpg" else ".png")
        f.outputStream().use {
            bmp.compress(if (jpeg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG, 90, it)
        }
        return f
    }

    fun importUri(ctx: Context, uri: Uri, sub: String, maxPx: Int, jpeg: Boolean = false): String? = runCatching {
        val bmp = decode(ImageDecoder.createSource(ctx.contentResolver, uri), maxPx)
        save(ctx, bmp, sub, jpeg).absolutePath
    }.getOrNull()

    fun importBytes(ctx: Context, bytes: ByteArray, sub: String, maxPx: Int, minPx: Int = 0): String? = runCatching {
        val bmp = decode(ImageDecoder.createSource(ByteBuffer.wrap(bytes)), maxPx)
        if (minOf(bmp.width, bmp.height) < minPx) return@runCatching null
        save(ctx, bmp, sub, false).absolutePath
    }.getOrNull()

    fun load(path: String): ImageBitmap? {
        if (path.isBlank()) return null
        synchronized(cache) { if (cache.containsKey(path)) return cache[path] }
        val img = runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
        synchronized(cache) { if (img != null) cache[path] = img }
        return img
    }
}
