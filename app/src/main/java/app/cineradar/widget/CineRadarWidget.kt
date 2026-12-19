package app.cineradar.widget

import android.content.Context
import android.content.Intent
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
import app.cineradar.ui.CinePalette as P
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class CineRadarWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.getSharedPreferences("cineradar_widget", Context.MODE_PRIVATE)
        val title = prefs.getString("next_title", "No confirmed dates yet") ?: "No confirmed dates yet"
        val rawDate = prefs.getString("next_date", "INDIA THEATRICAL RELEASE") ?: "INDIA THEATRICAL RELEASE"
        val countdown = prefs.getString("countdown", "CHECKING RELEASE FEEDS") ?: "CHECKING RELEASE FEEDS"
        val source = prefs.getString("source_label", "PUBLIC RSS SOURCES") ?: "PUBLIC RSS SOURCES"
        val date = rawDate.substringAfter("•", rawDate).trim().let { raw ->
            try { LocalDate.parse(raw).format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", Locale.ENGLISH)).uppercase(Locale.ENGLISH) }
            catch (_: Exception) { raw.uppercase(Locale.ENGLISH) }
        }
        val number = Regex("^\\d+").find(countdown)?.value
        val urgent = number?.toLongOrNull()?.let { it <= 7L } ?: (countdown == "RELEASING TODAY")
        val accent = if (urgent) P.Magenta else P.Saffron
        val action = actionStartActivity(Intent(context, MainActivity::class.java))

        provideContent {
            Column(
                GlanceModifier.fillMaxSize().background(ColorProvider(P.Background))
                    .appWidgetBackground().cornerRadius(26.dp).clickable(action)
                    .padding(13.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.CenterVertically) {
                    Text("CINERADAR", style = TextStyle(color=ColorProvider(P.TextPrimary),fontSize=12.sp,fontWeight=FontWeight.Bold))
                    Spacer(GlanceModifier.defaultWeight())
                    Text("INDIA  /  PREMIERE RADAR", style = TextStyle(color=ColorProvider(P.Saffron),fontSize=8.sp,fontWeight=FontWeight.Bold))
                }
                Spacer(GlanceModifier.height(9.dp))
                Row(
                    GlanceModifier.fillMaxWidth().defaultWeight().background(ColorProvider(P.Surface))
                        .cornerRadius(20.dp).padding(12.dp),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Column(GlanceModifier.defaultWeight(), verticalAlignment=Alignment.Vertical.CenterVertically) {
                        Text(title, maxLines=2, style=TextStyle(color=ColorProvider(P.TextPrimary),fontSize=20.sp,fontWeight=FontWeight.Bold))
                        Spacer(GlanceModifier.height(7.dp))
                        Text(date, maxLines=1, style=TextStyle(color=ColorProvider(P.TextSecondary),fontSize=9.sp,fontWeight=FontWeight.Medium))
                        Spacer(GlanceModifier.height(4.dp))
                        Text("INDIA THEATRICAL RELEASE", maxLines=1, style=TextStyle(color=ColorProvider(P.TextSecondary),fontSize=8.sp,fontWeight=FontWeight.Medium))
                    }
                    Spacer(GlanceModifier.width(10.dp))
                    Column(
                        GlanceModifier.width(88.dp).fillMaxHeight().background(ColorProvider(P.Elevated))
                            .cornerRadius(16.dp).padding(8.dp),
                        verticalAlignment=Alignment.Vertical.CenterVertically,
                        horizontalAlignment=Alignment.Horizontal.CenterHorizontally
                    ) {
                        if (number != null) {
                            Text(number, style=TextStyle(color=ColorProvider(accent),fontSize=34.sp,fontWeight=FontWeight.Bold))
                            Text("DAYS TO GO", maxLines=1, style=TextStyle(color=ColorProvider(P.TextPrimary),fontSize=8.sp,fontWeight=FontWeight.Bold))
                        } else {
                            Text(countdown, maxLines=3, style=TextStyle(color=ColorProvider(accent),fontSize=10.sp,fontWeight=FontWeight.Bold))
                        }
                    }
                }
                Spacer(GlanceModifier.height(6.dp))
                Text("·  ·  ·  ·  ·  ·  ·  ·  ·  ·  ·  ·  ·  ·", style=TextStyle(color=ColorProvider(P.Divider),fontSize=10.sp))
                Spacer(GlanceModifier.height(4.dp))
                Row(GlanceModifier.fillMaxWidth(), verticalAlignment=Alignment.Vertical.CenterVertically) {
                    Text(source.uppercase(Locale.ENGLISH), maxLines=1, style=TextStyle(color=ColorProvider(P.TextSecondary),fontSize=8.sp,fontWeight=FontWeight.Medium))
                    Spacer(GlanceModifier.defaultWeight())
                    Text("TAP TO OPEN", style=TextStyle(color=ColorProvider(P.Saffron),fontSize=8.sp,fontWeight=FontWeight.Bold))
                }
            }
        }
    }
}
