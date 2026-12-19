package app.cineradar.sync

import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.cineradar.widget.CineRadarWidget
import org.json.JSONObject
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class MidnightWidgetRefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        val today = LocalDate.now(ZoneId.systemDefault())
        val data = applicationContext.getSharedPreferences("cineradar_data", Context.MODE_PRIVATE)
        val records = JSONObject(data.getString("tracked_feed_items", "{}") ?: "{}")
        var nearest: JSONObject? = null
        val keys = records.keys()
        while (keys.hasNext()) {
            val item = records.optJSONObject(keys.next()) ?: continue
            if (item.optString("kind") != "RELEASES") continue
            val raw = item.optString("release_date")
            if (raw.isBlank()) continue
            val date = runCatching { LocalDate.parse(raw) }.getOrNull() ?: continue
            if (date.isBefore(today)) continue
            val current = nearest?.optString("release_date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (current == null || date.isBefore(current)) nearest = JSONObject(item.toString())
        }
        val widget = applicationContext.getSharedPreferences("cineradar_widget", Context.MODE_PRIVATE)
        if (nearest != null) {
            val date = LocalDate.parse(nearest!!.getString("release_date"))
            val days = ChronoUnit.DAYS.between(today, date)
            widget.edit()
                .putString("next_title", nearest!!.optString("title"))
                .putString("next_date", "INDIA RELEASE DATE • $date")
                .putString("countdown", when { days == 0L -> "RELEASING TODAY"; days < 0L -> "OUT NOW"; else -> "$days DAYS TO GO" })
                .putString("source_label", "BOLLYWOOD HUNGAMA")
                .putString("source_url", nearest!!.optString("link"))
                .apply()
        } else {
            widget.edit().putString("next_title", "No confirmed dates yet")
                .putString("next_date", "INDIA THEATRICAL RELEASE")
                .putString("countdown", "CHECKING RELEASE FEEDS")
                .putString("source_label", "PUBLIC RSS SOURCES").apply()
        }
        val manager = GlanceAppWidgetManager(applicationContext)
        manager.getGlanceIds(CineRadarWidget::class.java).forEach { CineRadarWidget().update(applicationContext, it) }
        Result.success()
    } catch (_: Exception) {
        Result.retry()
    }
}
