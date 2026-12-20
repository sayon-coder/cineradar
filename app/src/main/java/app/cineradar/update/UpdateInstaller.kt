package app.cineradar.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/** Downloads the APK and hands it to Android's PackageInstaller (the same API app stores use). */
object UpdateInstaller {
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()

    suspend fun download(ctx: Context, rel: UpdateChecker.Release, onProgress: (Long, Long) -> Unit): File =
        withContext(Dispatchers.IO) {
            val dir = File(ctx.cacheDir, "updates").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val out = File(dir, "cineradar-" + rel.versionCode + ".apk")
            val req = Request.Builder().url(rel.apkUrl).header("User-Agent", "CineRadar-Updater").build()
            client.newCall(req).execute().use { r ->
                if (!r.isSuccessful) error("Download failed (HTTP " + r.code + ")")
                val body = r.body ?: error("Empty download")
                val total = body.contentLength().takeIf { it > 0 } ?: rel.sizeBytes
                body.byteStream().use { input ->
                    out.outputStream().use { o ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            o.write(buf, 0, n)
                            done += n
                            onProgress(done, total)
                        }
                    }
                }
            }
            if (out.length() < 100_000) error("Downloaded file is too small to be the app.")
            out
        }

    fun install(ctx: Context, apk: File) {
        val installer = ctx.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(ctx.packageName)
        if (Build.VERSION.SDK_INT >= 31) {
            // Android 12+: lets a self-update skip the confirmation screen when the system allows it.
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            apk.inputStream().use { input ->
                session.openWrite("cineradar.apk", 0, apk.length()).use { out ->
                    input.copyTo(out)
                    session.fsync(out)
                }
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            val pi = PendingIntent.getBroadcast(
                ctx, id, Intent(ctx, InstallResultReceiver::class.java).setPackage(ctx.packageName), flags
            )
            ctx.getSharedPreferences("cineradar_update", Context.MODE_PRIVATE)
                .edit().putBoolean("installing", true).apply()
            session.commit(pi.intentSender)
        }
    }
}
