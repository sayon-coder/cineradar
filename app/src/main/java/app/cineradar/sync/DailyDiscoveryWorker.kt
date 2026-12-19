package app.cineradar.sync

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.cineradar.BuildConfig
import app.cineradar.widget.CineRadarWidget
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate

class DailyDiscoveryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    companion object { const val UNIQUE_WORK = "cineradar_daily_discovery" }
    private val client = OkHttpClient()

    override suspend fun doWork(): Result {
        if (BuildConfig.TMDB_ACCESS_TOKEN.isBlank()) return Result.success()
        return try {
            val prefs = applicationContext.getSharedPreferences("cineradar_data", Context.MODE_PRIVATE)
            val previous = JSONObject(prefs.getString("tracked_movies", "{}") ?: "{}")
            val current = JSONObject()
            val discovered = discoverHindiMovies()
            var widgetMovie: JSONObject? = null

            // TMDB's region filter can fall back to a primary/global date.
            // Verify candidates against the explicit IN release_dates record.
            for (index in 0 until minOf(discovered.length(), 12)) {
                val candidate = discovered.getJSONObject(index)
                val id = candidate.optInt("id")
                if (id <= 0) continue
                val indiaRelease = getIndiaTheatricalRelease(id) ?: continue
                val providers = getIndiaProviders(id)
                val title = candidate.optString("title", "Upcoming Bollywood release")
                val record = JSONObject()
                    .put("id", id)
                    .put("title", title)
                    .put("release_date", indiaRelease)
                    .put("providers", providers)
                    .put("poster_path", candidate.optString("poster_path"))
                current.put(id.toString(), record)

                val old = previous.optJSONObject(id.toString())
                if (old != null) {
                    if (old.optString("release_date") != indiaRelease) {
                        CineRadarNotifications.show(applicationContext, id, "Release date changed", "$title now has an India theatrical date of $indiaRelease.")
                    }
                    val oldProviders = old.optString("providers")
                    if (oldProviders.isBlank() && providers.isNotBlank()) {
                        CineRadarNotifications.show(applicationContext, id + 100000, "Now available to stream", "$title is now listed on $providers in India.")
                    }
                } else if (prefs.getBoolean("has_completed_first_sync", false)) {
                    CineRadarNotifications.show(applicationContext, id, "New Bollywood release discovered", "$title — India theatrical release: $indiaRelease.")
                }

                val existingDate = widgetMovie?.optString("release_date")
                if (existingDate == null || LocalDate.parse(indiaRelease).isBefore(LocalDate.parse(existingDate))) {
                    widgetMovie = record
                }
            }

            prefs.edit()
                .putString("tracked_movies", current.toString())
                .putBoolean("has_completed_first_sync", true)
                .putLong("last_sync_epoch", System.currentTimeMillis())
                .apply()

            widgetMovie?.let { movie ->
                val date = LocalDate.parse(movie.getString("release_date"))
                val days = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), date).coerceAtLeast(0)
                val posterPath = movie.optString("poster_path")
                if (posterPath.isNotBlank() && posterPath != "null") downloadPoster(posterPath)
                applicationContext.getSharedPreferences("cineradar_widget", Context.MODE_PRIVATE)
                    .edit()
                    .putString("next_title", movie.getString("title"))
                    .putString("next_date", "INDIA THEATRICAL  •  $date")
                    .putString("countdown", if (days == 0L) "RELEASING TODAY" else "$days DAYS TO GO")
                    .apply()
                CineRadarWidget().updateAll(applicationContext)
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun discoverHindiMovies(): JSONArray {
        val today = LocalDate.now()
        val path = "/discover/movie?include_adult=false&include_video=false&language=hi-IN&page=1&region=IN&sort_by=release_date.asc&with_original_language=hi&release_date.gte=$today"
        return getJson(path).optJSONArray("results") ?: JSONArray()
    }

    private fun getIndiaTheatricalRelease(movieId: Int): String? {
        val countries = getJson("/movie/$movieId/release_dates").optJSONArray("results") ?: return null
        for (i in 0 until countries.length()) {
            val country = countries.getJSONObject(i)
            if (country.optString("iso_3166_1") != "IN") continue
            val releases = country.optJSONArray("release_dates") ?: continue
            val dates = mutableListOf<String>()
            for (j in 0 until releases.length()) {
                val release = releases.getJSONObject(j)
                if (release.optInt("type") in listOf(2, 3)) {
                    val date = release.optString("release_date").take(10)
                    if (date.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) dates += date
                }
            }
            return dates.minOrNull()
        }
        return null
    }

    private fun getIndiaProviders(movieId: Int): String {
        val india = getJson("/movie/$movieId/watch/providers").optJSONObject("results")?.optJSONObject("IN") ?: return ""
        val names = mutableListOf<String>()
        listOf("flatrate", "free", "ads").forEach { key ->
            val entries = india.optJSONArray(key) ?: return@forEach
            for (i in 0 until entries.length()) {
                val name = entries.getJSONObject(i).optString("provider_name")
                if (name.isNotBlank() && name !in names) names += name
            }
        }
        return names.joinToString(", ")
    }

    private fun downloadPoster(path: String) {
        val request = Request.Builder().url("https://image.tmdb.org/t/p/w780$path").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return
            val bytes = response.body?.bytes() ?: return
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val options = BitmapFactory.Options().apply {
                inSampleSize = 2
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return
            File(applicationContext.filesDir, "cineradar_poster.jpg").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it)
            }
            bitmap.recycle()
        }
    }

    private fun getJson(path: String): JSONObject {
        val request = Request.Builder()
            .url("https://api.themoviedb.org/3$path")
            .header("Authorization", "Bearer ${BuildConfig.TMDB_ACCESS_TOKEN}")
            .header("accept", "application/json")
            .build()
        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("TMDB request failed: ${response.code}")
            JSONObject(response.body?.string().orEmpty())
        }
    }
}
