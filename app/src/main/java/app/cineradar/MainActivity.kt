package app.cineradar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.work.*
import app.cineradar.sync.DailyDiscoveryWorker
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scheduleDailyDiscovery()
        setContent { CineRadarScreen() }
    }

    private fun scheduleDailyDiscovery() {
        val request = PeriodicWorkRequestBuilder<DailyDiscoveryWorker>(24, TimeUnit.HOURS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            DailyDiscoveryWorker.UNIQUE_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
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
    MaterialTheme(colorScheme = darkColorScheme(
        background = Ink, surface = Panel, primary = Electric, secondary = Gold
    )) {
        Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF111A35), Ink)))) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(22.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                item {
                    Text("CINERADAR  /  INDIA", color = Gold, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("Your next
big-screen obsession.", color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
                    Text("Bollywood releases, tracked daily.", color = Color(0xFFB8C2D9))
                }
                item {
                    AnimatedVisibility(visible = entered, enter = fadeIn() + slideInVertically { it / 5 }) {
                        Card(
                            shape = RoundedCornerShape(28.dp),
                            colors = CardDefaults.cardColors(containerColor = Panel),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("YOUR DAILY PREMIERE RADAR", color = Gold, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                Text("The countdown starts here.", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("Connect a TMDB Read Access Token to load verified Bollywood titles and Indian release dates.", color = Color(0xFFB8C2D9))
                                Button(onClick = { /* daily sync is scheduled automatically */ }) { Text("Daily sync enabled") }
                            }
                        }
                    }
                }
                item {
                    Text("BUILT FOR THE BIG SCREEN", color = Electric, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Text("New discoveries  •  Date changes  •  OTT availability", color = Color.White)
                    Text("Release dates are India-first. Unconfirmed dates stay unconfirmed.", color = Color(0xFFB8C2D9), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
