package at.b05.vela.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

object Http {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
}

class HttpException(val code: Int, message: String) : IOException(message)

suspend fun Request.fetch(): String = withContext(Dispatchers.IO) {
    Http.client.newCall(this@fetch).execute().use { r ->
        val body = r.body?.string() ?: ""
        if (!r.isSuccessful) throw HttpException(r.code, "HTTP ${r.code}: ${body.take(200)}")
        body
    }
}

suspend fun fetchBytes(url: String, maxBytes: Long = 15L * 1024 * 1024): ByteArray = withContext(Dispatchers.IO) {
    val req = Request.Builder().url(url).header("User-Agent", "Vela").build()
    Http.client.newCall(req).execute().use { r ->
        if (!r.isSuccessful) throw HttpException(r.code, "HTTP ${r.code}")
        val body = r.body ?: throw IOException("Leere Antwort")
        if (body.contentLength() > maxBytes) throw IOException("Bild zu groß")
        body.bytes()
    }
}
