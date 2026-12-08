package by.myscooldiary.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import by.myscooldiary.app.MyScoolDiaryApplication
import by.myscooldiary.app.data.api.UnauthorizedException

/** Keeps the offline cache warm; failures are retried, never surfaced to the UI. */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        (applicationContext as MyScoolDiaryApplication).container.repository.syncInBackground()
        Result.success()
    } catch (e: UnauthorizedException) {
        Result.success()
    } catch (e: Exception) {
        Result.retry()
    }
}
