package app.cineradar.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.cineradar.sync.DailyDiscoveryWorker
import app.cineradar.widget.CineRadarWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Periodic background check (every ~6 hours, only with a network). */
class UpdateWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        runCatching { UpdateChecker.autoUpdate(applicationContext) }
        return Result.success()
    }
}

/** Android reports here when the install finishes, fails or needs one tap from the user. */
class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = confirmIntent(intent)
                UpdateChecker.setStatus(ctx, "Android needs one tap to finish the update.")
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (UpdateChecker.isForeground(ctx)) {
                        ctx.startActivity(confirm)
                    } else {
                        UpdateChecker.post(
                            ctx, 7002, "Finish updating CineRadar", "Tap to confirm the new version.",
                            PendingIntent.getActivity(ctx, 1, confirm, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                        )
                    }
                }
            }
            PackageInstaller.STATUS_SUCCESS -> UpdateChecker.setStatus(ctx, "Update installed.")
            else -> {
                ctx.getSharedPreferences("cineradar_update", Context.MODE_PRIVATE)
                    .edit().putBoolean("installing", false).apply()
                UpdateChecker.setStatus(ctx, "Install failed: " + msg + " (code " + status + ")")
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun confirmIntent(intent: Intent): Intent? =
        if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        else intent.getParcelableExtra(Intent.EXTRA_INTENT)
}

/** After ANY update of this app (ours or a manual install): refresh data and the widget. */
class PackageReplacedReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val app = ctx.applicationContext
        UpdateChecker.schedule(app)
        WorkManager.getInstance(app).enqueue(OneTimeWorkRequestBuilder<DailyDiscoveryWorker>().build())

        val p = app.getSharedPreferences("cineradar_update", Context.MODE_PRIVATE)
        if (p.getBoolean("installing", false)) {
            p.edit().putBoolean("installing", false).apply()
            val code = UpdateChecker.installedCode(app)
            UpdateChecker.setStatus(app, "Updated to build $code.")
            app.packageManager.getLaunchIntentForPackage(app.packageName)?.let { launch ->
                UpdateChecker.post(
                    app, 7003, "CineRadar updated", "Now on build $code. Your widget is refreshed.",
                    PendingIntent.getActivity(app, 2, launch, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                )
            }
        }

        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try { CineRadarWidget().updateAll(app) } finally { pending.finish() }
        }
    }
}
