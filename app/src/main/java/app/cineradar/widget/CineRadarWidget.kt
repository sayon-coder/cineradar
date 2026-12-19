package app.cineradar.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.cineradar.MainActivity
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class CineRadarWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.getSharedPreferences("cineradar_widget", Context.MODE_PRIVATE)
        val title = prefs.getString("next_title", "Your next premiere") ?: "Your next premiere"
        val rawDate = prefs.getString("next_date", "Daily Indian release radar") ?: "Daily Indian release radar"
        val countdown = prefs.getString("countdown", "RADAR UPDATED DAILY") ?: "RADAR UPDATED DAILY"
        val source = prefs.getString("source_label", "PUBLIC RSS SOURCES") ?: "PUBLIC RSS SOURCES"
        val date = rawDate.substringAfter("•", rawDate).trim().let { raw ->
            try {
                LocalDate.parse(raw).format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH)).uppercase(Locale.ENGLISH)
            } catch (_: Exception) { raw.uppercase(Locale.ENGLISH) }
        }
        val number = Regex("^\\d+").find(countdown)?.value
        val countdownLabel = if (number != null) countdown.substring(number.length).trim() else countdown

        provideContent {
            Column(
                GlanceModifier.fillMaxSize()
                    .background(Color(0xFF182944))
                    .appWidgetBackground()
                    .cornerRadius(28.dp)
                    .clickable(actionStartActivity(Intent(context, MainActivity::class.java)))
                    .padding(15.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.CenterVertically) {
                    Text("CINE", style = TextStyle(color = ColorProvider(Color(0xFFFFC857)), fontSize = 12.sp, fontWeight = FontWeight.Bold))
                    Text("RADAR", style = TextStyle(color = ColorProvider(Color.White), fontSize = 12.sp, fontWeight = FontWeight.Bold))
                    Spacer(GlanceModifier.defaultWeight())
                    Text("INDIA  /  PREMIERE TRACKER", style = TextStyle(color = ColorProvider(Color(0xFFB0BED8)), fontSize = 8.sp, fontWeight = FontWeight.Bold))
                }
                Spacer(GlanceModifier.height(11.dp))
                Row(
                    GlanceModifier.fillMaxWidth().defaultWeight()
                        .background(Color(0xFF223653))
                        .cornerRadius(19.dp)
                        .padding(12.dp),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Column(GlanceModifier.defaultWeight(), verticalAlignment = Alignment.Vertical.CenterVertically) {
                        Text(title, maxLines = 2, style = TextStyle(color = ColorProvider(Color.White), fontSize = 21.sp, fontWeight = FontWeight.Bold))
                        Spacer(GlanceModifier.height(8.dp))
                        Text(date, maxLines = 1, style = TextStyle(color = ColorProvider(Color(0xFFFF829C)), fontSize = 9.sp, fontWeight = FontWeight.Bold))
                        Spacer(GlanceModifier.height(4.dp))
                        Text("INDIA THEATRICAL RELEASE", style = TextStyle(color = ColorProvider(Color(0xFFB0BED8)), fontSize = 8.sp, fontWeight = FontWeight.Medium))
                    }
                    Spacer(GlanceModifier.width(9.dp))
                    Column(
                        GlanceModifier.width(88.dp).fillMaxHeight()
                            .background(Color(0xFF344966))
                            .cornerRadius(15.dp)
                            .padding(8.dp),
                        verticalAlignment = Alignment.Vertical.CenterVertically,
                        horizontalAlignment = Alignment.Horizontal.CenterHorizontally
                    ) {
                        if (number != null) {
                            Text(number, style = TextStyle(color = ColorProvider(Color(0xFFFFD477)), fontSize = 30.sp, fontWeight = FontWeight.Bold))
                            Text(countdownLabel, maxLines = 2, style = TextStyle(color = ColorProvider(Color.White), fontSize = 8.sp, fontWeight = FontWeight.Bold))
                        } else {
                            Text(countdown, maxLines = 3, style = TextStyle(color = ColorProvider(Color(0xFFFFD477)), fontSize = 10.sp, fontWeight = FontWeight.Bold))
                        }
                    }
                }
                Spacer(GlanceModifier.height(9.dp))
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.CenterVertically) {
                    Text(source.uppercase(Locale.ENGLISH), maxLines = 1, style = TextStyle(color = ColorProvider(Color(0xFFB0BED8)), fontSize = 8.sp, fontWeight = FontWeight.Medium))
                    Spacer(GlanceModifier.defaultWeight())
                    Text("TAP TO OPEN  ›", style = TextStyle(color = ColorProvider(Color(0xFFFFD477)), fontSize = 8.sp, fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}
