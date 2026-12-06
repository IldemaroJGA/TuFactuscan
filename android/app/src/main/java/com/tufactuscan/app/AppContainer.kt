package com.tufactuscan.app

import android.content.Context
import com.tufactuscan.app.data.remote.ApiFactory
import com.tufactuscan.app.data.repositorio.AuthRepository
import com.tufactuscan.app.data.repositorio.DocumentoRepository
import com.tufactuscan.app.data.repositorio.ProveedorRepository
import com.tufactuscan.app.data.sesion.SesionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers

/**
 * Contenedor de dependencias de la app (inyección de dependencias manual).
 *
 * Uso: se crea una sola vez en [TuFactuScanApp] y las pantallas obtienen de
 * aquí los repositorios que necesitan. Así cada clase recibe sus
 * dependencias desde fuera, igual que hace Spring en el backend, sin añadir
 * una librería de inyección para un proyecto de este tamaño.
 */
class AppContainer(context: Context) {

    /** Ámbito de corrutinas que vive mientras la app está abierta. */
    private val ambitoApp = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Contexto de la aplicación (no de una pantalla): lo necesitan el OCR y la lectura de imágenes y PDF. */
    val contexto: Context = context.applicationContext

    val sesiones = SesionRepository(context, ambitoApp)

    private val api = ApiFactory.crear { sesiones.tokenActual }

    val authRepository = AuthRepository(api, sesiones)
    val documentoRepository = DocumentoRepository(api)
    val proveedorRepository = ProveedorRepository(api)
}
