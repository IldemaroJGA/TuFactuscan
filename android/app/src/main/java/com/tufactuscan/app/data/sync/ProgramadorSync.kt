package com.tufactuscan.app.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/**
 * Programa la sincronización en segundo plano.
 *
 * Uso: [programar] se llama al abrir la app y cada vez que se guarda un
 * documento. WorkManager espera a que haya conexión (restricción
 * NetworkType.CONNECTED) y entonces ejecuta [TrabajoSincronizar]. Si falla
 * por un error temporal, lo reintenta con espera creciente (30 s, 1 min, 2 min...).
 */
class ProgramadorSync(context: Context) {

    private val workManager = WorkManager.getInstance(context.applicationContext)

    fun programar() {
        val peticion = OneTimeWorkRequestBuilder<TrabajoSincronizar>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        // Un solo trabajo con este nombre: si ya hay uno en marcha, el nuevo se pone detrás
        // (así un documento guardado mientras se sincroniza no se queda sin enviar).
        workManager.enqueueUniqueWork(NOMBRE, ExistingWorkPolicy.APPEND_OR_REPLACE, peticion)
    }

    private companion object {
        const val NOMBRE = "sincronizar-documentos"
    }
}
