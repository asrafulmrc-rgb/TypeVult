package com.typevault.service

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.typevault.domain.usecase.SmartCleanupUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class SmartCleanupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val smartCleanupUseCase: SmartCleanupUseCase
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return runCatching {
            smartCleanupUseCase.runScheduledCleanup()
            Result.success()
        }.getOrDefault(Result.retry())
    }
}
