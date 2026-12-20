package app.cineradar.sync

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * "Where to watch in India" from Watchmode.
 *
 * The user supplies a personal API key, stored only in this app's private
 * SharedPreferences. No key is bundled in the repository.
 *
 * Each title lookup uses one search request and one India-sources request.
 * Successful results are cached for three days; errors are cached for one hour.
 */
object Availability {
    enum class State { NO_KEY, PENDING, OK, EMPTY, ERROR }

    data class Platform(val name: String, val type: String, val url: String) {
        val label: String
            get() = when (type) {
                "sub" -> "SUBSCRIPTION"
                "free" -> "FREE"
                "rent" -> "RENT"
                "buy" -> "BUY"
                "purchase" -> "RENT/BUY"
                "tve" -> "TV APP"
                else -> type.uppercase(Locale.ENGLISH)
            }
    }

    data class Info(
        val state: State,
        val platforms: List<Platform>,
        val message: String = ""
    )

    private const val BASE = "https://api.watchmode.com/v1"
    private const val USER_AGENT = "CineRadar/0.7 (Android; personal app)"
    private const val SUCCESS_TTL_MS = 3L * 24 * 60 * 60 * 1000
    private const val ERROR_TTL_MS = 60L * 60 * 1000
    private val sourceOrder = listOf("sub", "free", "rent", "buy", "purchase", "tve")
    private val languageSuffix = Regex("""\s*\([^)]*\)\s*$""")

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun settings(context: Context) =
        context.getSharedPreferences("cineradar_settings", Context.MODE_PRIVATE)

    private fun cache(context: Context) =
        context.getSharedPreferences("cineradar_avail", Context.MODE_PRIVATE)

    private fun cacheKey(title: String) =
        Integer.toHexString(title.lowercase(Locale.ROOT).trim().hashCode())

    private fun rank(type: String) =
        sourceOrder.indexOf(type).let { if (it < 0) 99 else it }

    private fun stringOrEmpty(json: JSONObject, name: String): String =
        if (json.isNull(name)) "" else json.optString(name)

    fun key(context: Context): String =
        settings(context).getString("watchmode_key", "")?.trim().orEmpty()

    fun status(context: Context): String =
        settings(context).getString("watchmode_status", "").orEmpty()

    private fun setStatus(context: Context, value: String) {
        settings(context).edit().putString("watchmode_status", value).apply()
    }

    /** Save the key on this device and discard results obtained with the previous key. */
    fun saveKey(context: Context, value: String) {
        settings(context).edit()
            .putString("watchmode_key", value.trim())
            .putString("watchmode_status", "")
            .apply()
        cache(context).edit().clear().apply()
    }

    /** UI reads only the local cache; this method never performs network requests. */
    fun get(context: Context, title: String): Info {
        if (key(context).isBlank()) return Info(State.NO_KEY, emptyList())

        val raw = cache(context).getString(cacheKey(title), null)
            ?: return Info(State.PENDING, emptyList())
        val json = runCatching { JSONObject(raw) }.getOrNull()
            ?: return Info(State.PENDING, emptyList())

        val error = json.optString("error")
        if (error.isNotBlank()) return Info(State.ERROR, emptyList(), error)

        val array = json.optJSONArray("items") ?: JSONArray()
        val platforms = (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            Platform(
                name = item.optString("name"),
                type = item.optString("type"),
                url = item.optString("url")
            ).takeIf { it.name.isNotBlank() }
        }
        return Info(if (platforms.isEmpty()) State.EMPTY else State.OK, platforms)
    }

    /** Best platform name for the widget badge, e.g. "NETFLIX", or null. */
    fun badge(context: Context, title: String): String? {
        val info = get(context, title)
        return if (info.state == State.OK) {
            info.platforms.first().name.uppercase(Locale.ENGLISH).take(16)
        } else {
            null
        }
    }

    /**
     * Fetch availability only when the cache is stale.
     * Returns false on key, region, quota, or network errors so the worker can
     * stop spending credits on the remaining titles.
     */
    suspend fun ensure(context: Context, title: String, year: Int): Boolean =
        withContext(Dispatchers.IO) {
            val apiKey = key(context)
            if (apiKey.isBlank()) return@withContext true

            val store = cache(context)
            val cacheId = cacheKey(title)
            val previous = store.getString(cacheId, null)
                ?.let { runCatching { JSONObject(it) }.getOrNull() }

            if (previous != null) {
                val age = System.currentTimeMillis() - previous.optLong("at")
                val previousFailed = previous.optString("error").isNotBlank()
                val ttl = if (previousFailed) ERROR_TTL_MS else SUCCESS_TTL_MS
                if (age in 0 until ttl) return@withContext !previousFailed
            }

            val searchTitle = title.replace(languageSuffix, "").trim()
            val outcome = runCatching {
                lookup(apiKey, searchTitle, year)
            }.getOrElse {
                Outcome(null, "Could not reach Watchmode (network or connection blocked).")
            }

            val result = JSONObject().put("at", System.currentTimeMillis())
            if (outcome.error != null) {
                store.edit()
                    .putString(cacheId, result.put("error", outcome.error).toString())
                    .apply()
                setStatus(context, outcome.error)
                return@withContext false
            }

            val items = JSONArray()
            outcome.platforms.orEmpty().forEach { platform ->
                items.put(
                    JSONObject()
                        .put("name", platform.name)
                        .put("type", platform.type)
                        .put("url", platform.url)
                )
            }
            store.edit()
                .putString(cacheId, result.put("items", items).toString())
                .apply()

            setStatus(
                context,
                "Connected. Last check: $searchTitle (" +
                    outcome.platforms.orEmpty().size + " platforms listed in India)."
            )
            true
        }

    private data class Outcome(
        val platforms: List<Platform>?,
        val error: String?
    )

    private data class HttpResult(val code: Int, val body: String)

    private fun request(url: String, apiKey: String): HttpResult {
        val request = Request.Builder()
            .url(url)
            .header("X-API-Key", apiKey)
            .header("User-Agent", USER_AGENT)
            .build()

        return client.newCall(request).execute().use { response ->
            HttpResult(response.code, response.body?.string().orEmpty())
        }
    }

    private fun describeError(response: HttpResult): String {
        val detail = runCatching {
            val json = JSONObject(response.body)
            listOf("statusMessage", "message", "detail", "error")
                .firstNotNullOfOrNull { field ->
                    json.optString(field).takeIf { it.isNotBlank() }
                }.orEmpty()
        }.getOrDefault("")

        return when (response.code) {
            401, 403 ->
                "Watchmode rejected the key or India is not enabled on this plan " +
                    "(HTTP ${response.code}). $detail".trim()
            429 -> "Watchmode rate limit or monthly credits reached. Try again later."
            else -> "Watchmode error (HTTP ${response.code}). $detail".trim()
        }
    }

    private fun lookup(apiKey: String, title: String, year: Int): Outcome {
        val encodedTitle = URLEncoder.encode(title, "UTF-8")
        val search = request(
            "$BASE/search/?search_field=name&search_value=$encodedTitle&types=movie,tv",
            apiKey
        )
        if (search.code != 200) return Outcome(null, describeError(search))

        val results = JSONObject(search.body).optJSONArray("title_results") ?: JSONArray()
        var titleId = 0L
        for (index in 0 until results.length()) {
            val item = results.optJSONObject(index) ?: continue
            val resultYear = item.optInt("year", 0)
            val exactName = item.optString("name").equals(title, ignoreCase = true)
            val compatibleYear = resultYear == 0 || abs(resultYear - year) <= 1
            if (exactName && compatibleYear) {
                titleId = item.optLong("id")
                if (titleId != 0L) break
            }
        }

        // The title may not have reached Watchmode's catalogue yet.
        if (titleId == 0L) return Outcome(emptyList(), null)

        val sourceResponse = request("$BASE/title/$titleId/sources/?regions=IN", apiKey)
        if (sourceResponse.code != 200) {
            return Outcome(null, describeError(sourceResponse))
        }

        val sourceArray = JSONArray(sourceResponse.body)
        val byProvider = LinkedHashMap<String, Platform>()
        for (index in 0 until sourceArray.length()) {
            val source = sourceArray.optJSONObject(index) ?: continue
            val region = stringOrEmpty(source, "region")
            if (region.isNotBlank() && !region.equals("IN", ignoreCase = true)) continue

            val name = stringOrEmpty(source, "name")
            if (name.isBlank()) continue

            val type = stringOrEmpty(source, "type")
            val webUrl = stringOrEmpty(source, "web_url")
            // Free accounts may receive a message instead of a paid-plan deep link.
            val url = webUrl.takeIf {
                it.startsWith("https://", ignoreCase = true) ||
                    it.startsWith("http://", ignoreCase = true)
            }.orEmpty()

            val existing = byProvider[name]
            if (existing == null || rank(type) < rank(existing.type)) {
                byProvider[name] = Platform(name, type, url)
            }
        }

        return Outcome(byProvider.values.sortedBy { rank(it.type) }, null)
    }
}
