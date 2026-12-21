package app.parforall.data.imagery

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Fetches one photo or tile. Null when the service has no photo there (404/204). */
fun interface PhotoHttp {
    @Throws(IOException::class)
    fun get(url: String): ByteArray?
}

/** Plain HTTPS with a generic User-Agent; sends only the tile or area asked for. */
class UrlPhotoHttp(private val readTimeoutMs: Int = 60_000) : PhotoHttp {
    override fun get(url: String): ByteArray? {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 20_000
        conn.readTimeout = readTimeoutMs
        conn.setRequestProperty("User-Agent", "ParForAll-Android")
        try {
            return when (val code = conn.responseCode) {
                200 -> conn.inputStream.use { it.readBytes() }.also { bytes ->
                    // Image services answer some errors with 200 and a text body.
                    val type = conn.contentType.orEmpty()
                    if (!type.startsWith("image/") && bytes.size < 2_000) throw IOException("Not an image ($type)")
                }
                204, 404 -> null
                else -> throw IOException("HTTP $code")
            }
        } finally {
            conn.disconnect()
        }
    }
}
