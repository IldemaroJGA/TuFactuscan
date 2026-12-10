package com.tufactuscan.app

import com.tufactuscan.app.data.local.AlmacenFicheros
import com.tufactuscan.app.data.local.BaseDatosLocal
import com.tufactuscan.app.data.red.MonitorConexion
import com.tufactuscan.app.data.sync.ProgramadorSync
import com.tufactuscan.app.data.sync.Sincronizador
import android.content.Context
import com.tufactuscan.app.data.remote.ApiFactory
import com.tufactuscan.app.data.repositorio.AuthRepository
import com.tufactuscan.app.data.repositorio.DocumentoRepository
import com.tufactuscan.app.data.repositorio.EmpresaRepository
import com.tufactuscan.app.data.repositorio.UsuarioRepository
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

    /** Copia local de los documentos y proveedores (modo sin conexión). */
    val baseDatos = BaseDatosLocal.crear(context)
    private val almacenFicheros = AlmacenFicheros(context)

    /** Envío en segundo plano de lo guardado sin conexión (WorkManager). */
    val programadorSync = ProgramadorSync(context)
    /** Avisa de si el dispositivo tiene red (para el aviso «Sin conexión»). */
    val monitorConexion = MonitorConexion(context)

    val documentoRepository = DocumentoRepository(api, baseDatos, almacenFicheros, programadorSync)
    val proveedorRepository = ProveedorRepository(api, baseDatos.proveedores())
    val authRepository = AuthRepository(api, sesiones, documentoRepository)
    val sincronizador = Sincronizador(api, baseDatos, documentoRepository)
    /** Administración: usuarios y contraseña, y datos de la empresa (necesitan conexión). */
    val usuarioRepository = UsuarioRepository(api)
    val empresaRepository = EmpresaRepository(api, sesiones)
}
