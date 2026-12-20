package app.cineradar.update

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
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
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Checks the public GitHub release for a newer CineRadar build.
 * It checks releases and stages an APK in private cache for the Android installer.
 * Android always handles the installation confirmation; this app never installs silently.
 */
object UpdateChecker {
    const val REPO = "sayon-coder/cineradar"
    private const val TAG = "mobile-build"
    private const val CHANNEL = "cineradar_updates"
    private const val NOTIF_AVAILABLE = 7001
    private const val UA = "CineRadar-Update-Checker"
    private val codeLine = Regex("""versionCode:\s*(\d+)""")
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(40, TimeUnit.SECONDS)
        .build()

    data class Release(
        val versionCode: Long,
        val name: String,
        val apkUrl: String,
        val sizeBytes: Long
    )

    sealed class Outcome {
        data class Available(val release: Release) : Outcome()
        object UpToDate : Outcome()
        data class Error(val message: String) : Outcome()
    }

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences("cineradar_update", Context.MODE_PRIVATE)

    fun installedCode(ctx: Context): Long =
        PackageInfoCompat.getLongVersionCode(
            ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        )

    fun installedName(ctx: Context): String =
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName.orEmpty()

    fun status(ctx: Context): String =
        prefs(ctx).getString("status", "").orEmpty()

    private fun updateDirectory(ctx: Context): File =
        File(ctx.cacheDir, "updates")

    /** Remove only updater-owned temporary APK files, never user Downloads. */
    fun cleanupStagedApks(ctx: Context) {
        updateDirectory(ctx).deleteRecursively()
    }

    fun canRequestInstallPermission(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            ctx.packageManager.canRequestPackageInstalls()

    /** Download the verified GitHub release asset into app-private cache. */
    suspend fun downloadApk(ctx: Context, release: Release): File =
        withContext(Dispatchers.IO) {
            val uri = Uri.parse(release.apkUrl)
            require(
                uri.scheme == "https" &&
                    uri.host == "github.com" &&
                    uri.path.orEmpty().contains("/releases/download/")
            ) { "The update link is not a trusted GitHub release URL." }

            val directory = updateDirectory(ctx)
            if (!directory.exists() && !directory.mkdirs()) {
                throw IllegalStateException("Could not prepare temporary update storage.")
            }
            directory.listFiles()?.forEach { it.delete() }

            val partial = File(directory, "cineradar-update.apk.part")
            val apk = File(directory, "cineradar-update.apk")
            val request = Request.Builder()
                .url(release.apkUrl)
                .header("User-Agent", UA)
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("GitHub download failed (HTTP ${response.code}).")
                    }
                    val body = response.body
                        ?: throw IllegalStateException("GitHub returned an empty APK.")
                    body.byteStream().use { input ->
                        partial.outputStream().buffered().use { output ->
                            input.copyTo(output)
                        }
                    }
                }

                val downloaded = partial.length()
                if (downloaded < 1_000_000L ||
                    (release.sizeBytes > 0L && downloaded != release.sizeBytes)
                ) {
                    throw IllegalStateException("The downloaded APK is incomplete. Please try again.")
                }
                if (!partial.renameTo(apk)) {
                    partial.copyTo(apk, overwrite = true)
                    partial.delete()
                }
                apk
            } catch (error: Exception) {
                partial.delete()
                apk.delete()
                throw error
            }
        }

    /** Opens Android's normal package installer; the user must approve the update. */
    fun openInstaller(ctx: Context, apk: File) {
        val contentUri = FileProvider.getUriForFile(
            ctx,
            "${ctx.packageName}.fileprovider",
            apk
        )
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(contentUri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(intent)
    }

    private fun setStatus(ctx: Context, value: String) {
        prefs(ctx).edit().putString("status", value).apply()
    }

    fun pending(ctx: Context): Release? {
        val p = prefs(ctx)
        val code = p.getLong("rel_code", 0L)
        val url = p.getString("rel_url", "").orEmpty()
        if (url.isBlank() || code <= installedCode(ctx)) return null
        return Release(
            code,
            p.getString("rel_name", "").orEmpty(),
            url,
            p.getLong("rel_size", 0L)
        )
    }

    private fun save(ctx: Context, release: Release) {
        prefs(ctx).edit()
            .putLong("rel_code", release.versionCode)
            .putString("rel_name", release.name)
            .putString("rel_url", release.apkUrl)
            .putLong("rel_size", release.sizeBytes)
            .apply()
    }

    suspend fun check(ctx: Context): Outcome = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url("https://api.github.com/repos/$REPO/releases/tags/$TAG")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", UA)
                .build()

            client.newCall(request).execute().use { result ->
                if (!result.isSuccessful) {
                    return@withContext Outcome.Error(
                        "GitHub answered HTTP " + result.code + "."
                    )
                }

                val releaseJson = JSONObject(result.body?.string().orEmpty())
                val code = codeLine.find(releaseJson.optString("body"))
                    ?.groupValues?.get(1)?.toLongOrNull()
                    ?: return@withContext Outcome.Error(
                        "The latest release has no version number. Try again after the next build."
                    )

                val assets = releaseJson.optJSONArray("assets") ?: JSONArray()
                var apkUrl = ""
                var size = 0L

                for (index in 0 until assets.length()) {
                    val asset = assets.getJSONObject(index)
                    if (asset.optString("name") == "app-debug.apk") {
                        apkUrl = asset.optString("browser_download_url")
                        size = asset.optLong("size")
                        break
                    }
                }

                val uri = runCatching { Uri.parse(apkUrl) }.getOrNull()
                if (
                    uri == null ||
                    uri.scheme != "https" ||
                    uri.host != "github.com" ||
                    !uri.path.orEmpty().contains("/releases/download/")
                ) {
                    return@withContext Outcome.Error(
                        "The GitHub release does not contain a valid APK download link."
                    )
                }

                val release = Release(
                    code,
                    releaseJson.optString("name"),
                    apkUrl,
                    size
                )
                save(ctx, release)

                if (code > installedCode(ctx)) {
                    setStatus(ctx, "Build " + code + " is available.")
                    Outcome.Available(release)
                } else {
                    setStatus(ctx, "You are using the latest build.")
                    Outcome.UpToDate
                }
            }
        } catch (error: Exception) {
            val message = "Could not check GitHub (" + error.javaClass.simpleName + ")."
            setStatus(ctx, message)
            Outcome.Error(message)
        }
    }

    /** Background checks only send a notification. They never install an app update. */
    suspend fun checkAndNotify(ctx: Context) {
        when (val outcome = check(ctx)) {
            is Outcome.Available -> {
                val p = prefs(ctx)
                if (p.getLong("notified_code", 0L) != outcome.release.versionCode) {
                    val posted = post(
                        ctx,
                        NOTIF_AVAILABLE,
                        "CineRadar update available",
                        "Build " + outcome.release.versionCode + " is ready. Tap to review and download.",
                        openUpdateScreen(ctx)
                    )
                    if (posted) {
                        p.edit()
                            .putLong("notified_code", outcome.release.versionCode)
                            .apply()
                    }
                }
            }
            is Outcome.UpToDate, is Outcome.Error -> Unit
        }
    }

    fun schedule(ctx: Context) {
        val manager = WorkManager.getInstance(ctx)
        val network = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        manager.enqueueUniquePeriodicWork(
            "cineradar_update_check",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<UpdateWorker>(6, TimeUnit.HOURS)
                .setConstraints(network)
                .build()
        )

        manager.enqueueUniqueWork(
            "cineradar_update_now",
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<UpdateWorker>()
                .setConstraints(network)
                .build()
        )
    }

    fun openUpdateScreen(ctx: Context): PendingIntent =
        PendingIntent.getActivity(
            ctx,
            0,
            Intent(ctx, UpdateActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun post(
        ctx: Context,
        id: Int,
        title: String,
        text: String,
        pendingIntent: PendingIntent
    ): Boolean {
        if (
            Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false

        val manager = ctx.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL,
                "CineRadar update notifications",
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )

        val notification = Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        manager.notify(id, notification)
        return true
    }
}
