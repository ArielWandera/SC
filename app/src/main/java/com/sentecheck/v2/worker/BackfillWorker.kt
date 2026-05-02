package com.sentecheck.v2.worker

import android.content.Context
import android.security.keystore.KeyPermanentlyInvalidatedException
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.sentecheck.v2.SenteCheckApp
import com.sentecheck.v2.data.repository.SmsRepository

class BackfillWorker(
    ctx: Context,
    params: WorkerParameters
) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val app         = applicationContext as SenteCheckApp
        val securePrefs = app.securePrefs
        val repo        = SmsRepository(applicationContext, app.database, securePrefs.deviceId)
        val limit       = inputData.getInt(KEY_LIMIT, 500)

        var lastFound    = 0
        var lastInserted = 0

        return try {
            repo.runBackfill(limit).collect { progress ->
                lastFound    = progress.found
                lastInserted = progress.inserted
                setProgress(
                    workDataOf(KEY_FOUND to progress.found, KEY_INSERTED to progress.inserted)
                )
            }
            Result.success(workDataOf(KEY_FOUND to lastFound, KEY_INSERTED to lastInserted))
        } catch (e: KeyPermanentlyInvalidatedException) {
            // Biometric key invalidated (new fingerprint enrolled) — do not retry
            Result.failure(workDataOf(KEY_ERROR to "key_invalidated"))
        } catch (e: SecurityException) {
            // SMS permission revoked — do not retry, surface to UI
            Result.failure(workDataOf(KEY_ERROR to "permission_denied"))
        } catch (e: Exception) {
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val WORK_NAME    = "backfill"
        const val KEY_LIMIT    = "limit"
        const val KEY_FOUND    = "found"
        const val KEY_INSERTED = "inserted"
        const val KEY_ERROR    = "error"
    }
}
