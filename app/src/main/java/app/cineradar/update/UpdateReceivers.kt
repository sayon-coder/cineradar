package app.cineradar.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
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

/** Periodic update check. This worker only posts a notification; it never installs an APK. */
class UpdateWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        return try {
            UpdateChecker.checkAndNotify(applicationContext)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

/** Refresh feed data and the widget after a user completes an update through Android. */
class PackageReplacedReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        val app = ctx.applicationContext
        UpdateChecker.cleanupStagedApks(app)
        UpdateChecker.schedule(app)
        WorkManager.getInstance(app).enqueue(
            OneTimeWorkRequestBuilder<DailyDiscoveryWorker>().build()
        )

        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                CineRadarWidget().updateAll(app)
            } finally {
                pending.finish()
            }
        }
    }
}
