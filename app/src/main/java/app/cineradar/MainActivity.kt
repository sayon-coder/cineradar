package app.cineradar

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.work.*
import app.cineradar.sync.CineRadarNotifications
import app.cineradar.sync.DailyDiscoveryWorker
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CineRadarNotifications.createChannel(this)
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        scheduleDailyDiscovery()
        setContent { CineRadarScreen() }
    }

    private fun scheduleDailyDiscovery() {
        val now = ZonedDateTime.now()
        var next = now.withHour(8).withMinute(0).withSecond(0).withNano(0)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delay = Duration.between(now, next).toMinutes().coerceAtLeast(1)
        val periodic = PeriodicWorkRequestBuilder<DailyDiscoveryWorker>(24, TimeUnit.HOURS)
            .setInitialDelay(delay, TimeUnit.MINUTES).build()
        val work = WorkManager.getInstance(this)
        work.enqueueUniquePeriodicWork(DailyDiscoveryWorker.UNIQUE_WORK, ExistingPeriodicWorkPolicy.KEEP, periodic)
        work.enqueueUniqueWork("cineradar_first_feed_sync", ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<DailyDiscoveryWorker>().build())
    }
}

private val Ink = Color(0xFF080B14)
private val Panel = Color(0xFF151B2A)
private val Electric = Color(0xFFFF4D7D)
private val Gold = Color(0xFFFFC857)

@Composable
private fun CineRadarScreen() {
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    MaterialTheme(colorScheme = darkColorScheme(background = Ink, surface = Panel, primary = Electric, secondary = Gold)) {
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF18254A), Ink)))) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                item {
                    Text("CINERADAR  /  INDIA", color = Gold, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("Your next\nbig-screen obsession.", color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
                    Text("Bollywood releases, tracked daily.", color = Color(0xFFB8C2D9))
                }
                item {
                    AnimatedVisibility(visible = entered, enter = fadeIn() + slideInVertically { it / 5 }) {
                        Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("YOUR DAILY PREMIERE RADAR", color = Gold, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Text("TMDB-free. No API key. No account.", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("CineRadar reads public RSS announcements from Bollywood Hungama and NDTV Movies. A countdown appears only when the dedicated release-date feed publishes a full date.", color = Color(0xFFB8C2D9))
                                Text("Daily scan around 08:00 local time, plus an initial sync now. Android may defer background work to protect battery.", color = Color(0xFF9EABC8), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                item {
                    Text("YOUR ALERTS", color = Electric, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text("New release listings  •  release-date edits  •  OTT news announcements", color = Color.White)
                    Text("OTT news is not proof that a title is currently playable. Confirm availability in the streaming app.", color = Color(0xFFB8C2D9), style = MaterialTheme.typography.bodySmall)
                }
                item {
                    Text("SOURCES", color = Gold, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text("Bollywood Hungama Release Dates · NDTV Movies Bollywood · The Cine Buzz OTT + Web Series", color = Color.White)
                    Text("Personal, non-commercial RSS use. Headlines remain linked to their publishers.", color = Color(0xFF9EABC8), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
