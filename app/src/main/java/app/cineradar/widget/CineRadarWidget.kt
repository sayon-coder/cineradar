package app.cineradar.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.cineradar.MainActivity

class CineRadarWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.getSharedPreferences("cineradar_widget", Context.MODE_PRIVATE)
        val title = prefs.getString("next_title", "Your next premiere") ?: "Your next premiere"
        val date = prefs.getString("next_date", "Connect TMDB to begin daily discovery") ?: "Connect TMDB to begin daily discovery"
        val countdown = prefs.getString("countdown", "YOUR DAILY BOLLYWOOD RADAR") ?: "YOUR DAILY BOLLYWOOD RADAR"
        provideContent {
            Column(
                modifier = GlanceModifier.fillMaxSize()
                    .background(Color(0xFF090D19))
                    .clickable(actionStartActivity<MainActivity>())
                    .padding(16.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.CenterVertically) {
                    Text("CINERADAR", style = TextStyle(color = ColorProvider(Color(0xFFFFC857))))
                    Spacer(GlanceModifier.defaultWeight())
                    Text("INDIA  /  HINDI", style = TextStyle(color = ColorProvider(Color(0xFF9EABC8))))
                }
                Spacer(GlanceModifier.height(12.dp))
                Text(title, style = TextStyle(color = ColorProvider(Color(0xFFFFFFFF))))
                Spacer(GlanceModifier.height(5.dp))
                Text(date, style = TextStyle(color = ColorProvider(Color(0xFFFF557F))))
                Spacer(GlanceModifier.height(10.dp))
                Text(countdown, style = TextStyle(color = ColorProvider(Color(0xFFFFC857))))
                Spacer(GlanceModifier.defaultWeight())
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.CenterVertically) {
                    Text("DAILY UPDATE  •  TAP TO OPEN", style = TextStyle(color = ColorProvider(Color(0xFF9EABC8))))
                }
            }
        }
    }
}
