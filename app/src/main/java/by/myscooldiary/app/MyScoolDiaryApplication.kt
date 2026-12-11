package by.myscooldiary.app

import android.app.Application
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import by.myscooldiary.app.worker.SyncWorker
import java.util.concurrent.TimeUnit

class MyScoolDiaryApplication : Application() {
    lateinit var container: AppContainer
        private set

    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
            val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            val pending = container.updateStore.pendingDownloadId() ?: return
            if (id == pending) {
                container.updateStore.clearPendingDownload()
                if (container.updateInstaller.canInstallApks()) {
                    container.updateInstaller.openDownload(id)
                } else {
                    container.updateInstaller.openInstallPermissionSettings()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        runCatching {
            registerReceiver(downloadReceiver, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE))
        }
        scheduleSync()
    }

    override fun onTerminate() {
        runCatching { unregisterReceiver(downloadReceiver) }
        super.onTerminate()
    }

    private fun scheduleSync() {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "myscooldiary_sync",
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }
}
