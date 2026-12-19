package app.cineradar.widget

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.cineradar.MainActivity
import app.cineradar.ui.CinePalette as P
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.ui.graphics.Color as ComposeColor

class CineRadarWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.getSharedPreferences("cineradar_widget", Context.MODE_PRIVATE)
        val title = prefs.getString("next_title", "No confirmed dates yet") ?: "No confirmed dates yet"
        val rawDate = prefs.getString("next_date", "INDIA THEATRICAL RELEASE") ?: "INDIA THEATRICAL RELEASE"
        val countdown = prefs.getString("countdown", "CHECKING RELEASE FEEDS") ?: "CHECKING RELEASE FEEDS"
        val date = rawDate.substringAfter("•", rawDate).trim().let { raw ->
            try {
                LocalDate.parse(raw)
                    .format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH))
                    .uppercase(Locale.ENGLISH)
            } catch (_: Exception) {
                raw.uppercase(Locale.ENGLISH)
            }
        }
        val number = Regex("^\\d+").find(countdown)?.value
        val urgent = number?.toLongOrNull()?.let { it <= 7L } ?: (countdown == "RELEASING TODAY")

        // A poster is shown only when the cache belongs to this exact movie title.
        val posterFile = File(context.filesDir, "poster.jpg")
        val hasPoster = posterFile.exists() && prefs.getString("poster_title", "") == title
        val poster = if (hasPoster) BitmapFactory.decodeFile(posterFile.path) else null
        val art = WidgetArt.compose(
            poster,
            prefs.getInt("poster_scrim", 0xFF1B0B2E.toInt()),
            title.hashCode()
        )

        val accent: ComposeColor = if (poster != null) {
            ComposeColor(
                ColorUtils.blendARGB(
                    prefs.getInt("poster_accent", P.Saffron.toArgb()),
                    0xFFFFFFFF.toInt(),
                    0.25f
                )
            )
        } else if (urgent) {
            P.Magenta
        } else {
            P.Saffron
        }

        val white = ColorProvider(ComposeColor.White)
        val soft = ColorProvider(ComposeColor.White.copy(alpha = 0.78f))
        val action = actionStartActivity(Intent(context, MainActivity::class.java))

        provideContent {
            Box(GlanceModifier.fillMaxSize().appWidgetBackground().clickable(action)) {
                Image(
                    provider = ImageProvider(art),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = GlanceModifier.fillMaxSize().cornerRadius(26.dp)
                )
                Row(
                    GlanceModifier.fillMaxSize()
                        .padding(start = 16.dp, top = 14.dp, end = 8.dp, bottom = 14.dp)
                ) {
                    Column(GlanceModifier.defaultWeight().fillMaxHeight()) {
                        Text(
                            "CINERADAR",
                            maxLines = 1,
                            style = TextStyle(
                                color = ColorProvider(accent),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(GlanceModifier.defaultWeight())
                        Text(
                            title,
                            maxLines = 2,
                            style = TextStyle(
                                color = white,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(GlanceModifier.height(4.dp))
                        Text(
                            date,
                            maxLines = 1,
                            style = TextStyle(
                                color = soft,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium
                            )
                        )
                        Spacer(GlanceModifier.height(8.dp))
                        if (number != null) {
                            Row(verticalAlignment = Alignment.Vertical.Bottom) {
                                Text(
                                    number,
                                    style = TextStyle(
                                        color = ColorProvider(accent),
                                        fontSize = 32.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Spacer(GlanceModifier.width(6.dp))
                                Text(
                                    "DAYS\nTO GO",
                                    style = TextStyle(
                                        color = soft,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        } else {
                            Text(
                                countdown,
                                maxLines = 2,
                                style = TextStyle(
                                    color = ColorProvider(accent),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                    // The right half is intentionally open so the poster remains visible.
                    Spacer(GlanceModifier.defaultWeight())
                }
            }
        }
    }
}
