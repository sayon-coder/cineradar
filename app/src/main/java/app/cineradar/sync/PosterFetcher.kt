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
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * One cached poster per movie title (used by the widget AND the app list).
 * Keyless sources only:
 *   1) og:image from the release article
 *   2) Wikipedia's page-image API as a fallback
 * Nothing found -> the UI keeps its gradient design (a wrong poster is never shown).
 */
object PosterFetcher {
    private const val UA = "CineRadar/0.6 (Android; personal widget)"
    private const val RETRY_AFTER_MS = 3L * 24 * 3600 * 1000
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    private val metaTag = Regex("""<meta\s[^>]*>""", RegexOption.IGNORE_CASE)
    private val isOgImage = Regex("""(?:property|name)\s*=\s*["']og:image["']""", RegexOption.IGNORE_CASE)
    private val contentAttr = Regex("""content\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val langSuffix = Regex("""\s*\([^)]*\)\s*$""")

    private fun key(title: String) =
        Integer.toHexString(title.lowercase(Locale.ROOT).trim().hashCode())

    private fun dir(ctx: Context) = File(ctx.filesDir, "posters").apply { mkdirs() }

    private fun meta(ctx: Context) =
        ctx.getSharedPreferences("cineradar_posters", Context.MODE_PRIVATE)

    fun load(ctx: Context, title: String): Bitmap? {
        val file = File(dir(ctx), key(title) + ".jpg")
        return if (file.exists()) BitmapFactory.decodeFile(file.path) else null
    }

    /** Changes when a poster appears, so Compose can re-load it. 0 = none yet. */
    fun stamp(ctx: Context, title: String): Long =
        File(dir(ctx), key(title) + ".jpg").lastModified()

    /** (scrim, accent) colours taken from the poster, or null. */
    fun colors(ctx: Context, title: String): Pair<Int, Int>? {
        val prefs = meta(ctx)
        val cacheKey = key(title)
        return if (prefs.contains(cacheKey + "_scrim")) {
            prefs.getInt(cacheKey + "_scrim", 0) to prefs.getInt(cacheKey + "_accent", 0)
        } else {
            null
        }
    }

    /** Downloads the poster for [title] if missing. Failed lookups are retried after 3 days. */
    suspend fun ensure(ctx: Context, title: String, pageUrl: String, year: Int) =
        withContext(Dispatchers.IO) {
            val cacheKey = key(title)
            val prefs = meta(ctx)
            val file = File(dir(ctx), "$cacheKey.jpg")
            if (file.exists() && file.length() > 0L) return@withContext
            if (System.currentTimeMillis() - prefs.getLong(cacheKey + "_miss", 0L) < RETRY_AFTER_MS) {
                return@withContext
            }

            val searchTitle = title.replace(langSuffix, "").trim()
            val bitmap = runCatching { fromOgImage(pageUrl) }.getOrNull()
                ?: runCatching { fromWikipedia(searchTitle, year) }.getOrNull()

            if (bitmap == null) {
                prefs.edit().putLong(cacheKey + "_miss", System.currentTimeMillis()).apply()
                return@withContext
            }

            val saved = runCatching {
                file.outputStream().use { output ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 88, output)
                }
            }.getOrDefault(false)
            if (!saved) {
                file.delete()
                bitmap.recycle()
                return@withContext
            }

            val palette = Palette.from(bitmap).maximumColorCount(16).generate()
            val scrim = palette.getDarkMutedColor(
                palette.getDarkVibrantColor(0xFF1B0B2E.toInt())
            )
            val accent = palette.getVibrantColor(
                palette.getLightVibrantColor(0xFFFFB454.toInt())
            )
            prefs.edit()
                .putInt(cacheKey + "_scrim", scrim)
                .putInt(cacheKey + "_accent", accent)
                .remove(cacheKey + "_miss")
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
        val tag = metaTag.findAll(head)
            .map { it.value }
            .firstOrNull { isOgImage.containsMatchIn(it) } ?: return null
        val raw = contentAttr.find(tag)?.groupValues?.get(1)?.replace("&amp;", "&") ?: return null
        val url = base.resolve(raw) ?: return null
        if (url.toString().contains("logo", ignoreCase = true)) return null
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
        // A wrong poster is worse than none: the page title must contain the movie title.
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
        if (bounds.outWidth < 300 || bounds.outHeight < 300) return null // logos / icons

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 640) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }
}
