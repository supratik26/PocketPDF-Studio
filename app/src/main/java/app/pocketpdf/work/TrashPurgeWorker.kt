package app.pocketpdf.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.pocketpdf.PocketPdfApp
import java.util.concurrent.TimeUnit

/** Once a day: delete documents that have been in Trash for 30 days, then re-measure sizes. */
class TrashPurgeWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val repository = (applicationContext as PocketPdfApp).container.repository
        repository.purgeExpiredTrash()
        repository.recomputeSizes()
        return Result.success()
    }

    companion object {
        private const val UNIQUE_NAME = "trash-purge"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<TrashPurgeWorker>(1, TimeUnit.DAYS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }
    }
}
