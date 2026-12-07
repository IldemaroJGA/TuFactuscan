package com.tufactuscan.app.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.tufactuscan.app.TuFactuScanApp
import com.tufactuscan.app.data.sesion.EstadoSesion
import kotlinx.coroutines.flow.first

/**
 * Tarea en segundo plano (WorkManager) que sincroniza con el servidor.
 *
 * Uso: no se crea a mano; la programa [ProgramadorSync]. Android la ejecuta
 * cuando hay conexión, aunque la app esté cerrada, y la repite si falla:
 * - Sin sesión: no hace nada.
 * - Error temporal (sin red, servidor caído, 429): Result.retry(), Android
 *   vuelve a intentarlo más tarde, cada vez esperando más.
 * - Token rechazado (401): vuelve al login conservando los pendientes.
 */
class TrabajoSincronizar(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {

    override suspend fun doWork(): Result {
        val contenedor = (applicationContext as TuFactuScanApp).contenedor

        // Espera a que se lea la sesión guardada (la app puede estar recién abierta)
        val sesion = contenedor.sesiones.estado.first { it !is EstadoSesion.Cargando }
        if (sesion !is EstadoSesion.Activa) return Result.success()

        return when (val fin = contenedor.sincronizador.sincronizar()) {
            is FinSync.Ok -> Result.success()
            is FinSync.Fallo -> when {
                fin.sesionCaducada -> {
                    contenedor.authRepository.sesionCaducada()
                    Result.success()
                }
                fin.temporal -> Result.retry()
                else -> Result.success()
            }
        }
    }
}
