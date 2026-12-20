package app.cineradar.sync

import android.content.Context
import android.util.Xml
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import app.cineradar.widget.CineRadarWidget
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

class DailyDiscoveryWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    companion object {
        const val UNIQUE_WORK = "cineradar_daily_discovery"

        // The NDTV news/gossip feed has been removed. Release dates remain sourced
        // only from Bollywood Hungama; Cine Buzz feeds still power OTT announcements.
        private val feeds = listOf(
            Feed(
                "bollywood-hungama-releases",
                "https://www.bollywoodhungama.com/rss/movie-release-date.xml",
                Kind.RELEASES
            ),
            Feed(
                "cinebuzz-ott",
                "https://www.thecinebuzz.in/rss/category/ott",
                Kind.OTT
            ),
            Feed(
                "cinebuzz-web-series",
                "https://www.thecinebuzz.in/rss/category/web-series",
                Kind.OTT
            )
        )

        private val datePatterns = listOf(
            Regex("\\b(20\\d{2}-\\d{2}-\\d{2})\\b"),
            Regex(
                "\\b(\\d{1,2}\\s+(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\s+20\\d{2})\\b",
                RegexOption.IGNORE_CASE
            ),
            Regex(
                "\\b((?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\s+\\d{1,2},?\\s+20\\d{2})\\b",
                RegexOption.IGNORE_CASE
            ),
            Regex("\\b(\\d{1,2}/\\d{1,2}/20\\d{2})\\b")
        )
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    override suspend fun doWork(): Result {
        return try {
            val prefs = applicationContext.getSharedPreferences(
                "cineradar_data",
                Context.MODE_PRIVATE
            )
            val oldItems = JSONObject(prefs.getString("tracked_feed_items", "{}") ?: "{}")
            val current = JSONObject(oldItems.toString())

            // Remove records created by the retired NDTV gossip/news feed.
            val obsoleteKeys = mutableListOf<String>()
            val existingKeys = current.keys()
            while (existingKeys.hasNext()) {
                val storedKey = existingKeys.next()
                val record = current.optJSONObject(storedKey) ?: continue
                if (
                    record.optString("source") == "ndtv-bollywood" ||
                    record.optString("kind") == "NEWS"
                ) {
                    obsoleteKeys += storedKey
                }
            }
            obsoleteKeys.forEach { current.remove(it) }
            val fetched = mutableListOf<Pair<Feed, Item>>()
            var successfulFeeds = 0

            feeds.forEach { feed ->
                try {
                    fetch(feed).forEach { fetched += feed to it }
                    successfulFeeds++
                } catch (_: Exception) {
                    // A failed publisher feed must not discard data from other feeds.
                }
            }
            if (successfulFeeds == 0) return Result.retry()

            val firstSync = prefs.getBoolean("has_completed_first_sync", false)
            val today = LocalDate.now(ZoneId.systemDefault())
            var nearest: JSONObject? = null

            fetched.forEach { (feed, item) ->
                val recordKey = "${feed.id}:${item.guid.ifBlank { item.link.ifBlank { item.title } }}"
                val date = if (feed.kind == Kind.RELEASES) {
                    findDate(item.title + " " + item.description)
                } else {
                    null
                }

                current.put(
                    recordKey,
                    JSONObject()
                        .put("title", item.title)
                        .put("link", item.link)
                        .put("release_date", date ?: "")
                        .put("source", feed.id)
                        .put("kind", feed.kind.name)
                )

                val old = oldItems.optJSONObject(recordKey)
                if (old != null && date != null) {
                    val oldDate = old.optString("release_date")
                    if (oldDate.isNotBlank() && oldDate != date) {
                        CineRadarNotifications.show(
                            applicationContext,
                            recordKey.hashCode(),
                            "Release date changed",
                            "${item.title}: $oldDate → $date. Source: Bollywood Hungama."
                        )
                    }
                } else if (old == null && firstSync) {
                    when (feed.kind) {
                        Kind.RELEASES -> CineRadarNotifications.show(
                            applicationContext,
                            recordKey.hashCode(),
                            "New Bollywood release listing",
                            item.title
                        )
                        Kind.OTT -> if (isOttNews(item.title + " " + item.description)) {
                            CineRadarNotifications.show(
                                applicationContext,
                                recordKey.hashCode(),
                                "New OTT announcement",
                                "${item.title}. Confirm availability in the streaming app."
                            )
                        }
                    }
                }

                if (feed.kind == Kind.RELEASES && date != null) {
                    val parsed = LocalDate.parse(date)
                    if (!parsed.isBefore(today)) {
                        val currentNearest = nearest
                            ?.optString("release_date")
                            ?.let { LocalDate.parse(it) }
                        if (currentNearest == null || parsed.isBefore(currentNearest)) {
                            nearest = JSONObject()
                                .put("title", item.title)
                                .put("release_date", date)
                                .put("source", "BOLLYWOOD HUNGAMA")
                                .put("link", item.link)
                        }
                    }
                }
            }

            // Preserve release history so a temporary publisher outage does not
            // blank an already-known upcoming date.
            val storedKeys = current.keys()
            while (storedKeys.hasNext()) {
                val record = current.optJSONObject(storedKeys.next()) ?: continue
                if (record.optString("kind") != Kind.RELEASES.name) continue

                val dateText = record.optString("release_date")
                if (dateText.isBlank()) continue
                val parsed = try {
                    LocalDate.parse(dateText)
                } catch (_: Exception) {
                    continue
                }
                if (parsed.isBefore(today)) continue

                val nearestDate = nearest
                    ?.optString("release_date")
                    ?.let { LocalDate.parse(it) }
                if (nearestDate == null || parsed.isBefore(nearestDate)) {
                    nearest = JSONObject()
                        .put("title", record.optString("title"))
                        .put("release_date", dateText)
                        .put("source", "BOLLYWOOD HUNGAMA")
                        .put("link", record.optString("link"))
                }
            }

            // Keep the local feed history bounded.
            val keys = mutableListOf<String>()
            val iterator = current.keys()
            while (iterator.hasNext()) keys += iterator.next()
            keys.take((keys.size - 500).coerceAtLeast(0)).forEach { current.remove(it) }

            prefs.edit()
                .putString("tracked_feed_items", current.toString())
                .putBoolean("has_completed_first_sync", true)
                .putLong("last_sync_epoch", System.currentTimeMillis())
                .putInt("last_successful_feed_count", successfulFeeds)
                .apply()

            val widgetPrefs = applicationContext.getSharedPreferences(
                "cineradar_widget",
                Context.MODE_PRIVATE
            )
            if (nearest != null) {
                val releaseDate = LocalDate.parse(nearest!!.getString("release_date"))
                val days = java.time.temporal.ChronoUnit.DAYS.between(today, releaseDate)

                widgetPrefs.edit()
                    .putString("next_title", nearest!!.getString("title"))
                    .putString("next_date", "INDIA RELEASE DATE  •  $releaseDate")
                    .putString(
                        "countdown",
                        when {
                            days < 0L -> "OUT NOW"
                            days == 0L -> "RELEASING TODAY"
                            else -> "$days DAYS TO GO"
                        }
                    )
                    .putString("source_label", nearest!!.getString("source"))
                    .putString("source_url", nearest!!.getString("link"))
                    .apply()
            } else {
                widgetPrefs.edit()
                    .putString("next_title", "No confirmed date yet")
                    .putString("next_date", "CHECKING INDIAN RELEASE ANNOUNCEMENTS")
                    .putString("countdown", "RADAR UPDATED DAILY")
                    .putString("source_label", "PUBLIC RSS SOURCES")
                    .apply()
            }
            widgetPrefs.edit()
                .putLong("last_sync_epoch", System.currentTimeMillis())
                .apply()

            // Keep the next eight dated releases ready for both the app and widget.
            val upcomingTop = current.keys().asSequence()
                .mapNotNull { current.optJSONObject(it) }
                .filter { it.optString("kind") == Kind.RELEASES.name }
                .mapNotNull { record ->
                    val date = runCatching {
                        LocalDate.parse(record.optString("release_date"))
                    }.getOrNull() ?: return@mapNotNull null

                    if (date.isBefore(today)) {
                        null
                    } else {
                        Triple(
                            date,
                            record.optString("title"),
                            record.optString("link")
                        )
                    }
                }
                .distinctBy { it.second.lowercase(Locale.ROOT) }
                .sortedBy { it.first }
                .take(8)
                .toList()

            // Posters use no API key. They are best-effort and never block release sync.
            upcomingTop.forEach { (date, title, link) ->
                runCatching {
                    PosterFetcher.ensure(
                        applicationContext,
                        title,
                        link,
                        date.year
                    )
                }
            }

            // Availability is optional. Stop after the first key/region/quota error
            // instead of spending credits on every remaining release.
            for ((date, title, _) in upcomingTop) {
                if (!Availability.ensure(applicationContext, title, date.year)) break
            }

            val glanceManager = GlanceAppWidgetManager(applicationContext)
            glanceManager.getGlanceIds(CineRadarWidget::class.java).forEach { glanceId ->
                CineRadarWidget().update(applicationContext, glanceId)
            }

            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private fun fetch(feed: Feed): List<Item> {
        val request = Request.Builder()
            .url(feed.url)
            .header("User-Agent", "CineRadar/0.7 (Android RSS reader)")
            .header(
                "Accept",
                "application/rss+xml, application/atom+xml, application/xml, text/xml"
            )
            .build()

        return client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code} from ${feed.id}")

            val parser = Xml.newPullParser()
            parser.setInput(
                response.body?.byteStream() ?: error("Empty RSS body"),
                null
            )
            val result = mutableListOf<Item>()
            var event = parser.eventType
            var insideItem = false
            var tag = ""
            var title = ""
            var link = ""
            var guid = ""
            var description = ""

            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        val name = parser.name.lowercase(Locale.ROOT)
                        if (name == "item" || name == "entry") {
                            insideItem = true
                            title = ""
                            link = ""
                            guid = ""
                            description = ""
                        } else if (insideItem) {
                            tag = name
                            if (name == "link") {
                                link = parser.getAttributeValue(null, "href") ?: ""
                            }
                        }
                    }

                    XmlPullParser.TEXT, XmlPullParser.CDSECT -> if (insideItem) {
                        val value = parser.text.orEmpty()
                        when (tag) {
                            "title" -> title += value
                            "link" -> link += value
                            "guid", "id" -> guid += value
                            "description", "summary", "content", "content:encoded" ->
                                description += value
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        val name = parser.name.lowercase(Locale.ROOT)
                        if (insideItem && (name == "item" || name == "entry")) {
                            val cleanTitle = clean(title)
                            if (cleanTitle.isNotBlank()) {
                                result += Item(
                                    cleanTitle,
                                    link.trim(),
                                    guid.trim(),
                                    clean(description)
                                )
                            }
                            insideItem = false
                        }
                        tag = ""
                    }
                }
                event = parser.next()
            }
            result
        }
    }

    private fun findDate(text: String): String? {
        datePatterns.forEachIndexed { index, regex ->
            val raw = regex.find(text)?.groupValues?.getOrNull(1)
                ?: return@forEachIndexed
            val formats = when (index) {
                0 -> listOf(DateTimeFormatter.ISO_LOCAL_DATE)
                1 -> listOf("d MMM yyyy", "d MMMM yyyy").map {
                    DateTimeFormatter.ofPattern(it, Locale.US)
                }
                2 -> listOf("MMM d yyyy", "MMMM d yyyy", "MMM d, yyyy", "MMMM d, yyyy").map {
                    DateTimeFormatter.ofPattern(it, Locale.US)
                }
                else -> listOf("d/M/yyyy", "M/d/yyyy").map {
                    DateTimeFormatter.ofPattern(it, Locale.US)
                }
            }

            formats.forEach { format ->
                try {
                    return LocalDate.parse(raw.replace(",", ""), format).toString()
                } catch (_: Exception) {
                }
            }
        }
        return null
    }

    private fun clean(value: String) = value
        .replace(Regex("<[^>]*>"), " ")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&nbsp;", " ")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace(Regex("\\s+"), " ")
        .trim()

    private fun isOttNews(text: String): Boolean {
        val value = text.lowercase(Locale.ROOT)
        return listOf(
            "netflix",
            "prime video",
            "amazon prime",
            "jiohotstar",
            "hotstar",
            "zee5",
            "sonyliv",
            "aha",
            "ott release",
            "streaming on",
            "digital premiere"
        ).any { it in value }
    }

    private data class Feed(val id: String, val url: String, val kind: Kind)
    private enum class Kind { RELEASES, OTT }
    private data class Item(
        val title: String,
        val link: String,
        val guid: String,
        val description: String
    )
}
