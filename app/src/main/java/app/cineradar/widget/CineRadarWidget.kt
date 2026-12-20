package app.cineradar.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import app.cineradar.MainActivity
import app.cineradar.sync.Availability
import app.cineradar.sync.PosterFetcher
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class CineRadarWidget : GlanceAppWidget() {
    private val langSuffix = Regex(
        "\\s*\\((Hindi|English|Tamil|Telugu|Malayalam|Kannada|Bengali|Marathi|Punjabi|Gujarati)\\)\\s*$",
        RegexOption.IGNORE_CASE
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.getSharedPreferences("cineradar_widget", Context.MODE_PRIVATE)
        val rawTitle = prefs.getString("next_title", "No confirmed dates yet")
            ?: "No confirmed dates yet"
        val rawDate = prefs.getString("next_date", "INDIA THEATRICAL RELEASE")
            ?: "INDIA THEATRICAL RELEASE"
        val countdown = prefs.getString("countdown", "CHECKING RELEASE FEEDS")
            ?: "CHECKING RELEASE FEEDS"

        val language = langSuffix.find(rawTitle)?.groupValues?.get(1)
            ?.uppercase(Locale.ENGLISH)
        val title = rawTitle.replace(langSuffix, "").trim()
        val dateText = rawDate.substringAfter("•", rawDate).trim().let { raw ->
            try {
                LocalDate.parse(raw)
                    .format(DateTimeFormatter.ofPattern("EEE dd MMM", Locale.ENGLISH))
                    .uppercase(Locale.ENGLISH)
            } catch (_: Exception) {
                raw.uppercase(Locale.ENGLISH)
            }
        }
        val days = Regex("^\\d+").find(countdown)?.value?.toLongOrNull()

        // Poster and palette are shared with the app list and cached by the sync worker.
        val poster = PosterFetcher.load(context, rawTitle)
        val colors = PosterFetcher.colors(context, rawTitle)
        val scrim = colors?.first ?: 0xFF2A1040.toInt()
        val accent = colors?.second?.let {
            ColorUtils.blendARGB(it, 0xFFFFFFFF.toInt(), 0.25f)
        } ?: 0xFFFFB454.toInt()

        val info = CardInfo(
            title = title,
            language = language,
            dateText = dateText,
            days = days,
            statusText = if (days == null) countdown else null,
            badge = Availability.badge(context, rawTitle) ?: "IN THEATRES",
            scrim = scrim,
            accent = accent
        )
        val artwork = WidgetArt.compose(context, poster, info)
        poster?.recycle()

        val description = buildString {
            append(title)
            language?.let { append(" ($it)") }
            append(", ").append(dateText)
            append(", ").append(countdown.lowercase(Locale.ENGLISH))
        }
        val action = actionStartActivity(Intent(context, MainActivity::class.java))

        provideContent {
            Image(
                provider = ImageProvider(artwork),
                contentDescription = description,
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.fillMaxSize()
                    .appWidgetBackground()
                    .cornerRadius(26.dp)
                    .clickable(action)
            )
        }
    }
}
