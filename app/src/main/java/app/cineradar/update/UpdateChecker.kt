package app.cineradar.update

import android.Manifest
import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Self-update from the public GitHub release "mobile-build".
 * The CI workflow writes "versionCode: N" into the release text and gives every build a higher
 * versionCode, so the app can tell whether the release is newer than what is installed.
 */
object UpdateChecker {
    const val REPO = "sayon-coder/cineradar"
    private const val TAG = "mobile-build"
    private const val CHANNEL = "cineradar_updates"
    private const val NOTIF_AVAILABLE = 7001
    private const val RETRY_MS = 12L * 3600 * 1000
    private const val UA = "CineRadar-Updater"
    private val codeLine = Regex("""versionCode:\s*(\d+)""")
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(40, TimeUnit.SECONDS).build()

    data class Release(val versionCode: Long, val name: String, val apkUrl: String, val sizeBytes: Long)

    sealed class Outcome {
        data class Available(val release: Release) : Outcome()
        object UpToDate : Outcome()
        data class Error(val message: String) : Outcome()
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("cineradar_update", Context.MODE_PRIVATE)

    fun installedCode(ctx: Context): Long =
        PackageInfoCompat.getLongVersionCode(ctx.packageManager.getPackageInfo(ctx.packageName, 0))

    fun installedName(ctx: Context): String =
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName.orEmpty()

    fun autoEnabled(ctx: Context): Boolean = prefs(ctx).getBoolean("auto", true)
    fun setAuto(ctx: Context, on: Boolean) = prefs(ctx).edit().putBoolean("auto", on).apply()
    fun status(ctx: Context): String = prefs(ctx).getString("status", "").orEmpty()
    fun setStatus(ctx: Context, s: String) = prefs(ctx).edit().putString("status", s).apply()

    /** The last release we saw, if it is newer than the installed build. */
    fun pending(ctx: Context): Release? {
        val p = prefs(ctx)
        val code = p.getLong("rel_code", 0L)
        val url = p.getString("rel_url", "").orEmpty()
        if (url.isBlank() || code <= installedCode(ctx)) return null
        return Release(code, p.getString("rel_name", "").orEmpty(), url, p.getLong("rel_size", 0L))
    }

    private fun save(ctx: Context, r: Release) = prefs(ctx).edit()
        .putLong("rel_code", r.versionCode).putString("rel_name", r.name)
        .putString("rel_url", r.apkUrl).putLong("rel_size", r.sizeBytes).apply()

    suspend fun check(ctx: Context): Outcome = withContext(Dispatchers.IO) {
        try {
            val req = Request.Builder().url("https://api.github.com/repos/$REPO/releases/tags/$TAG")
                .header("Accept", "application/vnd.github+json").header("User-Agent", UA).build()
            client.newCall(req).execute().use { r ->
                if (!r.isSuccessful) return@withContext Outcome.Error("GitHub answered HTTP \${r.code}.")
                val o = JSONObject(r.body?.string().orEmpty())
                val code = codeLine.find(o.optString("body"))?.groupValues?.get(1)?.toLongOrNull()
                    ?: return@withContext Outcome.Error("The latest release has no versionCode line yet. Push a build with the new workflow first.")
                val assets = o.optJSONArray("assets") ?: JSONArray()
                var url = ""
                var size = 0L
                for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.optString("name").endsWith(".apk")) {
                        url = a.optString("browser_download_url"); size = a.optLong("size"); break
                    }
                }
                if (url.isBlank()) return@withContext Outcome.Error("The latest release has no APK file.")
                val rel = Release(code, o.optString("name"), url, size)
                save(ctx, rel)
                if (code > installedCode(ctx)) Outcome.Available(rel) else Outcome.UpToDate
            }
        } catch (e: Exception) {
            Outcome.Error("Could not reach GitHub (" + e.javaClass.simpleName + ").")
        }
    }

    /** Runs in the background worker: install by itself when allowed, otherwise tell the user once. */
    suspend fun autoUpdate(ctx: Context) {
        val o = check(ctx)
        if (o !is Outcome.Available) return
        val rel = o.release
        val p = prefs(ctx)
        val now = System.currentTimeMillis()
        val triedRecently = p.getLong("attempt_code", 0L) == rel.versionCode &&
            now - p.getLong("attempt_at", 0L) < RETRY_MS
        val canAuto = autoEnabled(ctx) && ctx.packageManager.canRequestPackageInstalls() &&
            !isMetered(ctx) && !isForeground(ctx)
        if (canAuto && !triedRecently) {
            p.edit().putLong("attempt_code", rel.versionCode).putLong("attempt_at", now).apply()
            try {
                val apk = UpdateInstaller.download(ctx, rel) { _, _ -> }
                UpdateInstaller.install(ctx, apk)
                return
            } catch (_: Exception) {
                // fall through to a normal notification
            }
        }
        if (p.getLong("notified_code", 0L) != rel.versionCode) {
            p.edit().putLong("notified_code", rel.versionCode).apply()
            post(ctx, NOTIF_AVAILABLE, "CineRadar update ready",
                "Build \${rel.versionCode} is available. Tap to install.", openUpdateScreen(ctx))
        }
    }

    fun schedule(ctx: Context) {
        val wm = WorkManager.getInstance(ctx)
        val net = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        wm.enqueueUniquePeriodicWork(
            "cineradar_update_check", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<UpdateWorker>(6, TimeUnit.HOURS).setConstraints(net).build()
        )
        wm.enqueueUniqueWork(
            "cineradar_update_now", ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<UpdateWorker>().setConstraints(net).build()
        )
    }

    private fun isMetered(ctx: Context): Boolean =
        ctx.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered

    fun isForeground(ctx: Context): Boolean {
        val am = ctx.getSystemService(ActivityManager::class.java)
        return am.runningAppProcesses?.any {
            it.processName == ctx.packageName &&
                it.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
        } == true
    }

    fun openUpdateScreen(ctx: Context): PendingIntent = PendingIntent.getActivity(
        ctx, 0, Intent(ctx, UpdateActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    fun post(ctx: Context, id: Int, title: String, text: String, pi: PendingIntent) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "CineRadar app updates", NotificationManager.IMPORTANCE_DEFAULT)
        )
        val n = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title).setContentText(text)
            .setContentIntent(pi).setAutoCancel(true).build()
        nm.notify(id, n)
    }
}
