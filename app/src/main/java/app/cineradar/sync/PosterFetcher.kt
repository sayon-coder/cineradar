package app.cineradar.sync

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Finds one poster/key-art image for the next upcoming movie and caches it on disk.
 * No API key or paid service is required:
 *   1) og:image from the release article
 *   2) Wikipedia's free page-image API as a fallback
 *
 * If neither source produces a suitable image, the widget keeps its designed
 * gradient background rather than displaying a potentially incorrect poster.
 */
object PosterFetcher {
    private const val UA = "CineRadar/0.5 (Android; personal widget)"
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    private val metaTag = Regex("""<meta\s[^>]*>""", RegexOption.IGNORE_CASE)
    private val isOgImage = Regex("""(?:property|name)\s*=\s*["']og:image["']""", RegexOption.IGNORE_CASE)
    private val contentAttr = Regex("""content\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)

    suspend fun refresh(context: Context, pageUrl: String, title: String, year: Int) =
        withContext(Dispatchers.IO) {
            val widget = context.getSharedPreferences("cineradar_widget", Context.MODE_PRIVATE)
            val file = File(context.filesDir, "poster.jpg")
            val alreadyHave = widget.getString("poster_title", "") == title && file.exists()
            if (alreadyHave) return@withContext

            val bitmap = runCatching { fromOgImage(pageUrl) }.getOrNull()
                ?: runCatching { fromWikipedia(title, year) }.getOrNull()

            if (bitmap == null) {
                // Never leave the previous movie's poster next to a new title.
                file.delete()
                widget.edit().remove("poster_title").apply()
                return@withContext
            }

            val saved = runCatching {
                file.outputStream().use { output ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 88, output)
                }
            }.getOrDefault(false)
            if (!saved) {
                file.delete()
                widget.edit().remove("poster_title").apply()
                bitmap.recycle()
                return@withContext
            }

            val palette = Palette.from(bitmap).maximumColorCount(16).generate()
            val scrim = palette.getDarkMutedColor(palette.getDarkVibrantColor(0xFF1B0B2E.toInt()))
            val accent = palette.getVibrantColor(palette.getLightVibrantColor(0xFFFFB454.toInt()))
            widget.edit()
                .putString("poster_title", title)
                .putInt("poster_scrim", scrim)
                .putInt("poster_accent", accent)
                .apply()
            bitmap.recycle()
        }

    private fun fromOgImage(pageUrl: String): Bitmap? {
        val base = pageUrl.toHttpUrlOrNull() ?: return null
        val req = Request.Builder().url(base).header("User-Agent", UA).build()
        // og tags live in <head>, so read only the first ~300 KB.
        val head = client.newCall(req).execute().use { response ->
            if (!response.isSuccessful) return null
            val src = response.body?.byteStream() ?: return null
            val buffer = ByteArray(300_000)
            var read = 0
            while (read < buffer.size) {
                val count = src.read(buffer, read, buffer.size - read)
                if (count < 0) break
                read += count
            }
            String(buffer, 0, read, Charsets.UTF_8)
        }
        val tag = metaTag.findAll(head).map { it.value }
            .firstOrNull { isOgImage.containsMatchIn(it) } ?: return null
        val raw = contentAttr.find(tag)?.groupValues?.get(1)?.replace("&amp;", "&") ?: return null
        val url = base.resolve(raw) ?: return null
        return download(url.toString())
    }

    private fun fromWikipedia(title: String, year: Int): Bitmap? {
        val query = URLEncoder.encode("$title $year film", "UTF-8")
        val api = "https://en.wikipedia.org/w/api.php?action=query&format=json&generator=search" +
            "&gsrsearch=$query&gsrlimit=3&prop=pageimages&piprop=thumbnail&pithumbsize=900"
        val req = Request.Builder().url(api).header("User-Agent", UA).build()
        val json = client.newCall(req).execute().use { response ->
            if (!response.isSuccessful) return null
            response.body?.string() ?: return null
        }
        val pages = JSONObject(json).optJSONObject("query")?.optJSONObject("pages") ?: return null
        // A wrong poster is worse than no poster: require the film title to match.
        val best = pages.keys().asSequence()
            .mapNotNull { pages.optJSONObject(it) }
            .filter {
                it.optString("title").contains(title, ignoreCase = true) && it.has("thumbnail")
            }
            .minByOrNull { it.optInt("index", 99) } ?: return null
        return download(best.getJSONObject("thumbnail").getString("source"))
    }

    private fun download(url: String): Bitmap? {
        val req = Request.Builder().url(url).header("User-Agent", UA).build()
        val bytes = client.newCall(req).execute().use { response ->
            if (!response.isSuccessful) return null
            response.body?.bytes()?.takeIf { it.size in 1..6_000_000 }
        } ?: return null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth < 300 || bounds.outHeight < 300) return null // Reject logos and icons.

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 900) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }
}
