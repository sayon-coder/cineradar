package app.cineradar.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.cineradar.BuildConfig
import app.cineradar.widget.CineRadarWidget
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.time.LocalDate

class DailyDiscoveryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    companion object { const val UNIQUE_WORK = "cineradar_daily_discovery" }
    private val client = OkHttpClient()

    override suspend fun doWork(): Result {
        if (BuildConfig.TMDB_ACCESS_TOKEN.isBlank()) return Result.retry()
        return try {
            val today = LocalDate.now()
            val url = "https://api.themoviedb.org/3/discover/movie?include_adult=false&include_video=false&language=hi-IN&page=1&region=IN&sort_by=primary_release_date.asc&with_original_language=hi&release_date.gte=$today"
            val request = Request.Builder().url(url)
                .header("Authorization", "Bearer ${BuildConfig.TMDB_ACCESS_TOKEN}")
                .header("accept", "application/json").build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return Result.retry()
                val json = JSONObject(response.body?.string().orEmpty())
                val results = json.optJSONArray("results") ?: return Result.success()
                if (results.length() > 0) {
                    val movie = results.getJSONObject(0)
                    val title = movie.optString("title", "Upcoming Bollywood release")
                    val date = movie.optString("release_date", "Date unconfirmed")
                    applicationContext.getSharedPreferences("cineradar_widget", Context.MODE_PRIVATE)
                        .edit().putString("next_title", title).putString("next_date", date)
                        .putString("countdown", "INDIA THEATRICAL RELEASE").apply()
                    CineRadarWidget().updateAll(applicationContext)
                }
            }
            Result.success()
        } catch (_: Exception) { Result.retry() }
    }
}
