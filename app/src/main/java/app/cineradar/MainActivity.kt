package app.cineradar

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.work.*
import app.cineradar.sync.Availability
import app.cineradar.sync.CineRadarNotifications
import app.cineradar.sync.DailyDiscoveryWorker
import app.cineradar.sync.MidnightWidgetRefreshWorker
import app.cineradar.sync.PosterFetcher
import app.cineradar.ui.CinePalette as P
import app.cineradar.ui.CineShapes as S
import app.cineradar.ui.CineType
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        CineRadarNotifications.createChannel(this)

        if (
            Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        val work = WorkManager.getInstance(this)
        work.enqueueUniqueWork(
            "cineradar_first_feed_sync",
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<DailyDiscoveryWorker>().build()
        )

        val now = ZonedDateTime.now(ZoneId.systemDefault())
        var eightAm = now.withHour(8).withMinute(0).withSecond(0).withNano(0)
        if (!eightAm.isAfter(now)) eightAm = eightAm.plusDays(1)
        val syncDelay = Duration.between(now, eightAm)
            .toMillis()
            .coerceAtLeast(60_000)

        val dailySync = PeriodicWorkRequestBuilder<DailyDiscoveryWorker>(
            24,
            TimeUnit.HOURS
        ).setInitialDelay(syncDelay, TimeUnit.MILLISECONDS).build()
        work.enqueueUniquePeriodicWork(
            DailyDiscoveryWorker.UNIQUE_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            dailySync
        )

        val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
        val midnightDelay = Duration.between(now, midnight)
            .toMillis()
            .coerceAtLeast(60_000)
        val midnightRefresh = PeriodicWorkRequestBuilder<MidnightWidgetRefreshWorker>(
            24,
            TimeUnit.HOURS
        ).setInitialDelay(midnightDelay, TimeUnit.MILLISECONDS).build()
        work.enqueueUniquePeriodicWork(
            "cineradar_midnight_widget_refresh",
            ExistingPeriodicWorkPolicy.UPDATE,
            midnightRefresh
        )

        app.cineradar.update.UpdateChecker.schedule(this)

        setContent { CineRadarScreen() }
    }
}

private data class ReleaseItem(
    val title: String,
    val date: LocalDate,
    val source: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CineRadarScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var refreshing by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var poll by remember { mutableIntStateOf(0) }
    var expanded by remember { mutableStateOf(false) }
    var entered by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        entered = true
        WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow("cineradar_first_feed_sync")
            .first { infos -> infos.isNotEmpty() && infos.all { it.state.isFinished } }
        refreshKey++
        poll++
    }

    // Refresh the UI only after the feed, poster, and optional availability work finishes.
    LaunchedEffect(refreshing) {
        if (refreshing) {
            val request = OneTimeWorkRequestBuilder<DailyDiscoveryWorker>().build()
            val manager = WorkManager.getInstance(context)
            manager.enqueue(request)
            manager.getWorkInfoByIdFlow(request.id)
                .first { info -> info?.state?.isFinished == true }
            refreshKey++
            poll++
            refreshing = false
        }
    }

    // Keep status labels responsive while a key check is running in the background.
    LaunchedEffect(refreshing) {
        if (refreshing) {
            repeat(8) {
                delay(6_000)
                poll++
            }
        }
    }

    val records = remember(refreshKey) {
        val prefs = context.getSharedPreferences(
            "cineradar_data",
            Context.MODE_PRIVATE
        )
        val json = JSONObject(prefs.getString("tracked_feed_items", "{}") ?: "{}")
        val result = mutableListOf<ReleaseItem>()
        val keys = json.keys()

        while (keys.hasNext()) {
            val item = json.optJSONObject(keys.next()) ?: continue
            if (item.optString("kind") != "RELEASES") continue

            val title = item.optString("title").trim()
            if (title.isBlank()) continue

            val date = item.optString("release_date")
                .takeIf(String::isNotBlank)
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?: continue

            result += ReleaseItem(title, date, item.optString("source"))
        }

        result.distinctBy { it.title.lowercase(Locale.ROOT) to it.date }
            .sortedWith(compareBy<ReleaseItem> { it.date }.thenBy { it.title })
    }

    val today = LocalDate.now(ZoneId.systemDefault())
    val upcoming = records.filter { !it.date.isBefore(today) }
    val nearest = upcoming.firstOrNull()
    val syncEpoch = context.getSharedPreferences("cineradar_data", 0)
        .getLong("last_sync_epoch", 0L)
    val synced = if (syncEpoch == 0L) {
        "WAITING FOR FIRST SYNC"
    } else {
        "LAST SYNCED " + java.text.SimpleDateFormat(
            "dd MMM · hh:mm a",
            Locale.getDefault()
        ).format(java.util.Date(syncEpoch))
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            background = P.Background,
            surface = P.Surface,
            surfaceVariant = P.Elevated,
            primary = P.Magenta,
            secondary = P.Saffron,
            onBackground = P.TextPrimary,
            onSurface = P.TextPrimary,
            onSurfaceVariant = P.TextSecondary
        ),
        typography = CineType.Typography
    ) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(P.Background, P.Surface, P.Background))
            )
        ) {
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { refreshing = true },
                modifier = Modifier.fillMaxSize()
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 16.dp,
                        bottom = 36.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "CINERADAR",
                                    color = P.TextPrimary,
                                    style = MaterialTheme.typography.titleLarge,
                                    letterSpacing = 2.sp
                                )
                                Spacer(Modifier.weight(1f))
                                Text(
                                    "INDIA",
                                    color = P.Saffron,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            Text(
                                "THE NEXT BIG SCREEN STORY.",
                                color = P.TextSecondary,
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                synced,
                                color = P.TextSecondary,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    item {
                        Text(
                            "UP NEXT",
                            color = P.Saffron,
                            style = MaterialTheme.typography.labelLarge
                        )
                        AnimatedVisibility(
                            visible = entered,
                            enter = fadeIn() + slideInVertically { it / 8 }
                        ) {
                            if (nearest == null) {
                                EmptyCard(
                                    "No confirmed dates yet",
                                    "Only full dates from the release-date feed are shown."
                                )
                            } else {
                                Hero(nearest, today, poll)
                            }
                        }
                    }

                    item { Heading("UPCOMING RELEASES", upcoming.size) }

                    if (upcoming.isEmpty()) {
                        item {
                            EmptyCard(
                                "No upcoming dates",
                                "Pull down to refresh the release-date feed."
                            )
                        }
                    } else {
                        items(
                            upcoming,
                            key = { it.title + it.date.toString() }
                        ) { release ->
                            ReleaseRow(release, today, poll)
                        }
                    }

                    item { app.cineradar.update.UpdateCard(poll) }

                    item { WatchSetup(poll) { refreshing = true } }

                    item {
                        Card(
                            shape = S.Card,
                            colors = CardDefaults.cardColors(containerColor = P.Surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "RADAR DETAILS",
                                        color = P.Saffron,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Spacer(Modifier.weight(1f))
                                    TextButton(onClick = { expanded = !expanded }) {
                                        Text(
                                            if (expanded) "LESS" else "MORE",
                                            color = P.Magenta
                                        )
                                    }
                                }
                                Text(
                                    "Alerts: new release listings, date changes and OTT announcements.",
                                    color = P.TextPrimary,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                if (expanded) {
                                    HorizontalDivider(
                                        color = P.Divider,
                                        modifier = Modifier.padding(vertical = 10.dp)
                                    )
                                    Text(
                                        "SOURCES",
                                        color = P.Saffron,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                    Text(
                                        "Bollywood Hungama Release Dates · The Cine Buzz OTT and Web Series · Watchmode for India availability (optional)",
                                        color = P.TextSecondary,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        "Platforms are shown only when Watchmode lists the title in India. India access depends on your Watchmode plan. Android may defer background refreshes to protect battery.",
                                        color = P.TextSecondary,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Hero(item: ReleaseItem, today: LocalDate, tick: Int) {
    val days = ChronoUnit.DAYS.between(today, item.date)
    Card(
        shape = S.Large,
        colors = CardDefaults.cardColors(containerColor = P.Surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Poster(item.title, Modifier.width(100.dp).height(146.dp), tick)
            Spacer(Modifier.width(15.dp))
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "INDIA THEATRICAL RELEASE",
                    color = P.TextSecondary,
                    style = MaterialTheme.typography.labelSmall
                )
                Text(
                    item.title,
                    color = P.TextPrimary,
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                DateChip(item.date)
                Text(
                    countdown(days),
                    color = if (days <= 7) P.Magenta else P.Saffron,
                    style = MaterialTheme.typography.headlineLarge
                )
                WhereToWatch(item.title, tick, full = true)
            }
        }
    }
}

@Composable
private fun ReleaseRow(item: ReleaseItem, today: LocalDate, tick: Int) {
    val days = ChronoUnit.DAYS.between(today, item.date)
    Card(
        shape = S.Card,
        colors = CardDefaults.cardColors(containerColor = P.Surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Poster(item.title, Modifier.size(60.dp, 82.dp), tick)
            Spacer(Modifier.width(13.dp))
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    item.title,
                    color = P.TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                DateChip(item.date)
                WhereToWatch(item.title, tick, full = false)
            }
            Text(
                countdown(days),
                color = if (days <= 7) P.Magenta else P.Saffron,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun Poster(
    title: String,
    modifier: Modifier = Modifier,
    tick: Int = 0
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val stamp = PosterFetcher.stamp(context, title)
    val bitmap = remember(title, stamp, tick) {
        PosterFetcher.load(context, title)?.asImageBitmap()
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = "$title poster",
            modifier = modifier.clip(S.Poster),
            contentScale = ContentScale.Crop
        )
        return
    }

    val colors = P.PosterGradients[
        Math.floorMod(title.lowercase(Locale.ROOT).hashCode(), P.PosterGradients.size)
    ]
    val initials = title.split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("")

    Box(
        modifier.clip(S.Poster)
            .background(Brush.linearGradient(colors))
            .padding(9.dp),
        contentAlignment = Alignment.BottomStart
    ) {
        Text(
            initials,
            color = P.TextPrimary,
            style = MaterialTheme.typography.headlineLarge,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun WhereToWatch(title: String, tick: Int, full: Boolean) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val info = remember(title, tick) { Availability.get(context, title) }

    if (!full) {
        val first = info.platforms.firstOrNull()
        Text(
            if (first != null) "ON " + first.name.uppercase(Locale.ENGLISH) else "IN THEATRES",
            color = if (first != null) P.Saffron else P.TextSecondary,
            style = MaterialTheme.typography.labelSmall
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "WHERE TO WATCH",
            color = P.Saffron,
            style = MaterialTheme.typography.labelSmall
        )

        when (info.state) {
            Availability.State.OK -> {
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    info.platforms.forEach { platform ->
                        Surface(
                            shape = S.Chip,
                            color = P.Elevated,
                            modifier = Modifier.clickable {
                                openUrl(context, platform.url)
                            }
                        ) {
                            Text(
                                platform.name.uppercase(Locale.ENGLISH) +
                                    " · " + platform.label,
                                Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                color = P.TextPrimary,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }

            Availability.State.EMPTY -> Text(
                "No streaming platform listed in India yet.",
                color = P.TextSecondary,
                style = MaterialTheme.typography.bodySmall
            )

            Availability.State.NO_KEY -> Text(
                "Add a free Watchmode key at the bottom of this screen to see platforms.",
                color = P.TextSecondary,
                style = MaterialTheme.typography.bodySmall
            )

            Availability.State.PENDING -> Text(
                "Checking platforms...",
                color = P.TextSecondary,
                style = MaterialTheme.typography.bodySmall
            )

            Availability.State.ERROR -> Text(
                info.message,
                color = P.Magenta,
                style = MaterialTheme.typography.bodySmall
            )
        }

        val searchTitle = title.replace(Regex("""\s*\([^)]*\)\s*$"""), "")
        val query = Uri.encode(searchTitle)
        Text(
            "CHECK ON JUSTWATCH  >",
            color = P.Magenta,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.clickable {
                openUrl(
                    context,
                    "https://www.justwatch.com/in/search?q=$query"
                )
            }
        )
    }
}

@Composable
private fun WatchSetup(tick: Int, onSaved: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var key by remember { mutableStateOf(Availability.key(context)) }
    val status = remember(tick) { Availability.status(context) }

    Card(
        shape = S.Card,
        colors = CardDefaults.cardColors(containerColor = P.Surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "WHERE TO WATCH SETUP",
                color = P.Saffron,
                style = MaterialTheme.typography.labelLarge
            )
            Text(
                "Add your Watchmode API key to check streaming platforms in India. The key stays on this phone. Each title uses up to two API credits and results are cached for three days. India availability depends on your plan.",
                color = P.TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
            OutlinedTextField(
                value = key,
                onValueChange = { key = it },
                singleLine = true,
                label = { Text("Watchmode API key") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = {
                        Availability.saveKey(context, key)
                        onSaved()
                    },
                    enabled = key.isNotBlank()
                ) {
                    Text("SAVE AND CHECK")
                }
                Spacer(Modifier.width(8.dp))
                TextButton(
                    onClick = {
                        openUrl(context, "https://api.watchmode.com/requestApiKey/")
                    }
                ) {
                    Text("GET FREE KEY", color = P.Magenta)
                }
            }
            if (status.isNotBlank()) {
                Text(
                    status,
                    color = P.TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun DateChip(date: LocalDate) {
    Surface(shape = S.Chip, color = P.Elevated) {
        Text(
            date.format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH))
                .uppercase(Locale.ENGLISH),
            Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            color = P.TextSecondary,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun Heading(text: String, count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            color = P.Saffron,
            style = MaterialTheme.typography.labelLarge
        )
        Spacer(Modifier.width(8.dp))
        Surface(shape = CircleShape, color = P.Elevated) {
            Text(
                count.toString(),
                Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                color = P.TextSecondary,
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun EmptyCard(title: String, body: String) {
    Card(
        shape = S.Card,
        colors = CardDefaults.cardColors(containerColor = P.Surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(19.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(
                title,
                color = P.TextPrimary,
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                body,
                color = P.TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

private fun countdown(days: Long) = when {
    days < 0L -> "OUT NOW"
    days == 0L -> "RELEASING TODAY"
    else -> "$days DAYS TO GO"
}

private fun openUrl(context: Context, url: String) {
    if (url.isBlank()) return
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
