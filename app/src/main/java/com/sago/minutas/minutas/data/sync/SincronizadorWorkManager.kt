package com.sago.minutas.minutas.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import com.sago.minutas.minutas.domain.Sincronizador
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject

class SincronizadorWorkManager @Inject constructor(
    @ApplicationContext private val context: Context,
) : Sincronizador {

    override fun encolarSincronizacion() {
        WorkManager.getInstance(context).enqueueUniqueWork(
            NOMBRE_TRABAJO,
            ExistingWorkPolicy.KEEP,
            solicitud(),
        )
    }

    override fun reintentarPendientes() {
        encolarSincronizacion()
    }

    private fun solicitud(): OneTimeWorkRequest = OneTimeWorkRequest.Builder(SyncPendientesWorker::class.java)
        .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
        .build()

    private companion object {
        const val NOMBRE_TRABAJO = "sync-minutas"
    }
}
