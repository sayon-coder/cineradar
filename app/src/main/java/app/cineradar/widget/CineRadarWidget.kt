package app.cineradar.widget

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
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
import androidx.glance.layout.ContentScale
import androidx.compose.ui.unit.sp
import app.cineradar.MainActivity
import java.io.File

class CineRadarWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.getSharedPreferences("cineradar_widget", Context.MODE_PRIVATE)
        val title = prefs.getString("next_title", "Your next premiere") ?: "Your next premiere"
        val date = prefs.getString("next_date", "Connect TMDB to begin daily discovery") ?: "Connect TMDB to begin daily discovery"
        val countdown = prefs.getString("countdown", "YOUR DAILY BOLLYWOOD RADAR") ?: "YOUR DAILY BOLLYWOOD RADAR"
        val posterFile = File(context.filesDir, "cineradar_poster.jpg")
        val poster = if (posterFile.exists()) BitmapFactory.decodeFile(posterFile.absolutePath) else null

        provideContent {
            Row(
                modifier = GlanceModifier.fillMaxSize()
                    .background(Color(0xFF090D19))
                    .clickable(actionStartActivity<MainActivity>())
                    .padding(14.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                if (poster != null) {
                    Image(
                        provider = ImageProvider(poster),
                        contentDescription = "$title movie poster",
                        contentScale = ContentScale.Crop,
                        modifier = GlanceModifier.width(88.dp).height(124.dp)
                    )
                    Spacer(GlanceModifier.width(14.dp))
                }
                Column(modifier = GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.Vertical.CenterVertically) {
                    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.CenterVertically) {
                        Text("CINERADAR", style = TextStyle(color = ColorProvider(Color(0xFFFFC857)), fontSize = 12.sp, fontWeight = FontWeight.Bold))
                        Spacer(GlanceModifier.defaultWeight())
                        Text("INDIA", style = TextStyle(color = ColorProvider(Color(0xFF9EABC8)), fontSize = 10.sp))
                    }
                    Spacer(GlanceModifier.height(10.dp))
                    Text(title, style = TextStyle(color = ColorProvider(Color(0xFFFFFFFF)), fontSize = 18.sp, fontWeight = FontWeight.Bold))
                    Spacer(GlanceModifier.height(5.dp))
                    Text(date, style = TextStyle(color = ColorProvider(Color(0xFFFF557F)), fontSize = 10.sp, fontWeight = FontWeight.Bold))
                    Spacer(GlanceModifier.height(9.dp))
                    Text(countdown, style = TextStyle(color = ColorProvider(Color(0xFFFFC857)), fontSize = 15.sp, fontWeight = FontWeight.Bold))
                    Spacer(GlanceModifier.defaultWeight())
                    Text("DAILY RADAR  •  TAP TO EXPLORE", style = TextStyle(color = ColorProvider(Color(0xFF9EABC8)), fontSize = 9.sp))
                }
            }
        }
    }
}
