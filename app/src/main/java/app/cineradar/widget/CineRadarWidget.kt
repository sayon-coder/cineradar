package app.cineradar.widget

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import app.cineradar.MainActivity

class CineRadarWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.getSharedPreferences("cineradar_widget", Context.MODE_PRIVATE)
        val title = prefs.getString("next_title", "Your next premiere") ?: "Your next premiere"
        val date = prefs.getString("next_date", "Daily Indian release radar") ?: "Daily Indian release radar"
        val countdown = prefs.getString("countdown", "TMDB-FREE  •  NO API KEY") ?: "TMDB-FREE  •  NO API KEY"
        val source = prefs.getString("source_label", "PUBLIC RSS SOURCES") ?: "PUBLIC RSS SOURCES"
        provideContent {
            Row(GlanceModifier.fillMaxSize().background(Color(0xFF090D19))
                .clickable(actionStartActivity(Intent(context, MainActivity::class.java))).padding(14.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically) {
                Column(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.Vertical.CenterVertically) {
                    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.CenterVertically) {
                        Text("CINERADAR", style = TextStyle(color = ColorProvider(Color(0xFFFFC857)), fontSize = 12.sp, fontWeight = FontWeight.Bold))
                        Spacer(GlanceModifier.defaultWeight())
                        Text("INDIA", style = TextStyle(color = ColorProvider(Color(0xFF9EABC8)), fontSize = 10.sp))
                    }
                    Spacer(GlanceModifier.height(10.dp))
                    Text(title, style = TextStyle(color = ColorProvider(Color.White), fontSize = 18.sp, fontWeight = FontWeight.Bold))
                    Spacer(GlanceModifier.height(5.dp))
                    Text(date, style = TextStyle(color = ColorProvider(Color(0xFFFF557F)), fontSize = 10.sp, fontWeight = FontWeight.Bold))
                    Spacer(GlanceModifier.height(9.dp))
                    Text(countdown, style = TextStyle(color = ColorProvider(Color(0xFFFFC857)), fontSize = 15.sp, fontWeight = FontWeight.Bold))
                    Spacer(GlanceModifier.defaultWeight())
                    Text("$source  •  TAP TO EXPLORE", style = TextStyle(color = ColorProvider(Color(0xFF9EABC8)), fontSize = 8.sp))
                }
            }
        }
    }
}
