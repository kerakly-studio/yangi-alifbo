package uz.yangialifbo.keyboard.voice

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.workDataOf

/**
 * Downloads the voice model in the background (survives closing the screen, no notification).
 * Needs `androidx.work:work-runtime`; goes to src/main/.../voice/ with the dependency after the rebase.
 */
class VoiceDownloadWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result = try {
        VoiceModelStore.download(applicationContext.filesDir, isCancelled = { isStopped }) { done, total ->
            setProgressAsync(workDataOf(KEY_DONE to done, KEY_TOTAL to total))
        }
        Result.success()
    } catch (e: ModelVerificationException) {
        Result.failure(workDataOf(KEY_ERROR to (e.message ?: "sha256"), KEY_CORRUPT to true))
    } catch (e: java.io.IOException) {
        // Network trouble is worth another try with WorkManager's backoff; a user cancel ends it.
        if (isStopped) Result.failure() else if (runAttemptCount < MAX_ATTEMPTS) Result.retry()
        else Result.failure(workDataOf(KEY_ERROR to (e.message ?: "network")))
    }

    companion object {
        const val UNIQUE_NAME = "voice_model_download"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        const val KEY_ERROR = "error"
        const val KEY_CORRUPT = "corrupt"
        private const val MAX_ATTEMPTS = 3

        fun start(context: Context, unmeteredOnly: Boolean) {
            val net = if (unmeteredOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
            val request = OneTimeWorkRequestBuilder<VoiceDownloadWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(net).build())
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(UNIQUE_NAME, ExistingWorkPolicy.REPLACE, request)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_NAME)
            // Partial files go away with the next start; remove them now too.
            VoiceModelStore.dir(context.filesDir).listFiles()?.filter { it.name.endsWith(".part") }?.forEach { it.delete() }
        }
    }
}
