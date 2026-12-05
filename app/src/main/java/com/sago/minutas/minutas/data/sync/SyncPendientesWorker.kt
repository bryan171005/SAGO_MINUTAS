package com.sago.minutas.minutas.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class SyncPendientesWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val sincronizador: SincronizadorPendientes,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = when (sincronizador.ejecutar()) {
        ResultadoSincronizacion.COMPLETADA -> Result.success()
        ResultadoSincronizacion.REINTENTAR -> Result.retry()
        ResultadoSincronizacion.SESION_INVALIDA -> Result.failure()
    }
}
