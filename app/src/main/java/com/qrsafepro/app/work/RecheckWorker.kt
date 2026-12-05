package com.qrsafepro.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.qrsafepro.app.QrSafeApp

/**
 * Une fois par semaine, revérifie les liens récents de l'historique. Les listes de sites
 * dangereux évoluent : un lien jugé sûr le jour du scan peut être signalé plus tard.
 */
class RecheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as QrSafeApp).container
        if (!container.settings.alertsEnabled.value) return Result.success()

        return runCatching { container.scanRepository.recheckRecentLinks() }
            .fold(
                onSuccess = { newlyDangerous ->
                    if (newlyDangerous > 0) AlertNotifier.notifyNewDangerousLinks(applicationContext, newlyDangerous)
                    Result.success()
                },
                onFailure = { Result.retry() },
            )
    }
}
