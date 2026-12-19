package app.cineradar.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.glance.color.Color
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.action.actionStartActivity
import app.cineradar.MainActivity

class CineRadarWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.getSharedPreferences("cineradar_widget", Context.MODE_PRIVATE)
        val title = prefs.getString("next_title", "Your next premiere") ?: "Your next premiere"
        val date = prefs.getString("next_date", "Waiting for your first daily sync") ?: "Waiting for your first daily sync"
        val countdown = prefs.getString("countdown", "DAILY BOLLYWOOD RADAR") ?: "DAILY BOLLYWOOD RADAR"
        provideContent {
            Column(
                modifier = GlanceModifier.fillMaxSize()
                    .background(Color(0xFF0B1020))
                    .padding(16.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.CenterVertically) {
                    Text("CINERADAR", style = TextStyle(color = ColorProvider(Color(0xFFFFC857))))
                    Spacer(GlanceModifier.defaultWeight())
                    Text("INDIA  /  HINDI", style = TextStyle(color = ColorProvider(Color(0xFF9EABC8))))
                }
                Spacer(GlanceModifier.height(10.dp))
                Text(title, style = TextStyle(color = ColorProvider(Color(0xFFFFFFFF))))
                Spacer(GlanceModifier.height(5.dp))
                Text(date, style = TextStyle(color = ColorProvider(Color(0xFFFF4D7D))))
                Spacer(GlanceModifier.height(8.dp))
                Text(countdown, style = TextStyle(color = ColorProvider(Color(0xFFB8C2D9))))
                Spacer(GlanceModifier.defaultWeight())
                Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.CenterVertically) {
                    Text("TAP TO EXPLORE", style = TextStyle(color = ColorProvider(Color(0xFFFFC857))))
                }
            }
        }
    }
}
