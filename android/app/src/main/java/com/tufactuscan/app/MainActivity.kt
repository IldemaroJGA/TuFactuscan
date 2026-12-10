package com.tufactuscan.app

import com.tufactuscan.app.data.local.Municipios
import com.tufactuscan.app.ui.registro.RegistroScreen
import com.tufactuscan.app.ui.registro.RegistroViewModel
import com.tufactuscan.app.ui.revision.DatosCliente
import com.tufactuscan.app.ui.admin.CambiarPasswordScreen
import com.tufactuscan.app.ui.admin.CambiarPasswordViewModel
import com.tufactuscan.app.ui.admin.CambioFiscalViewModel
import com.tufactuscan.app.ui.admin.EmpresaScreen
import com.tufactuscan.app.ui.admin.EmpresaViewModel
import com.tufactuscan.app.ui.admin.PantallaAdmin
import com.tufactuscan.app.ui.admin.ProveedoresScreen
import com.tufactuscan.app.ui.admin.ProveedoresViewModel
import com.tufactuscan.app.ui.admin.UsuariosScreen
import com.tufactuscan.app.ui.admin.UsuariosViewModel
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tufactuscan.app.data.sesion.EstadoSesion
import com.tufactuscan.app.escaner.Captura
import com.tufactuscan.app.ui.detalle.DetalleScreen
import com.tufactuscan.app.ui.detalle.DetalleViewModel
import com.tufactuscan.app.ui.documentos.DocumentosScreen
import com.tufactuscan.app.ui.documentos.DocumentosViewModel
import com.tufactuscan.app.ui.login.LoginScreen
import com.tufactuscan.app.ui.login.LoginViewModel
import com.tufactuscan.app.ui.revision.RevisionScreen
import com.tufactuscan.app.ui.revision.RevisionViewModel
import com.tufactuscan.app.ui.theme.TuFactuScanTheme
import java.util.UUID

/**
 * Única actividad de la app: aloja todas las pantallas de Compose.
 *
 * Uso: observa el estado de la sesión y muestra la pantalla que toca:
 * - Cargando: un indicador mientras se lee la sesión guardada.
 * - Sin sesión: el login.
 * - Con sesión: el listado de documentos y, desde el menú del usuario, las
 *   pantallas de administración (usuarios, datos de la empresa, proveedores
 *   y cambiar contraseña).
 * Al iniciar o cerrar sesión (o si el token caduca) la pantalla cambia sola.
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val contenedor = (application as TuFactuScanApp).contenedor

        setContent {
            TuFactuScanTheme {
                Surface(Modifier.fillMaxSize().safeDrawingPadding(), color = MaterialTheme.colorScheme.background) {
                    AppTuFactuScan(contenedor)
                }
            }
        }
    }
}

/** Elige la pantalla según el estado de la sesión. */
@Composable
private fun AppTuFactuScan(contenedor: AppContainer) {
    val estadoSesion by contenedor.sesiones.estado.collectAsStateWithLifecycle()

    when (val e = estadoSesion) {
        EstadoSesion.Cargando -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        EstadoSesion.SinSesion -> {
            // Login o registro de un cliente nuevo; la elección sobrevive al giro de pantalla
            var registrando by rememberSaveable { mutableStateOf(false) }
            if (registrando) {
                val vmRegistro = viewModel { RegistroViewModel(contenedor.authRepository, Municipios(contenedor.contexto)) }
                RegistroScreen(vmRegistro, onVolver = { registrando = false })
            } else {
                // viewModel { ... } crea el ViewModel una vez y lo conserva al girar la pantalla
                val vm = viewModel { LoginViewModel(contenedor.authRepository) }
                LoginScreen(vm, onRegistrarse = { registrando = true })
            }
        }
        is EstadoSesion.Activa -> {
            // La clave incluye el usuario: si se cierra sesión y entra otro, se crea un ViewModel nuevo
            // y nunca se ven por un instante los documentos del usuario anterior.
            val vm = viewModel(key = "documentos-${e.sesion.email}") {
                DocumentosViewModel(
                    contenedor.documentoRepository, contenedor.sincronizador,
                    contenedor.monitorConexion, contenedor.authRepository
                )
            }
            // Revisión de un documento recién escaneado. revisionId identifica cada escaneo y
            // sobrevive al giro de pantalla; la captura solo hace falta para crear su ViewModel.
            var revisionId by rememberSaveable { mutableStateOf<String?>(null) }
            var capturaNueva by remember { mutableStateOf<Captura?>(null) }
            // uuid del documento rechazado que se está corrigiendo (null = escaneo nuevo)
            var uuidCorregir by rememberSaveable { mutableStateOf<String?>(null) }

            val idRevision = revisionId
            if (idRevision != null) {
                val vmRevision = viewModel(key = "revision-$idRevision") {
                    RevisionViewModel(
                        capturaNueva, contenedor.contexto, contenedor.proveedorRepository,
                        contenedor.documentoRepository, contenedor.authRepository, e.sesion.nombre,
                        DatosCliente(e.sesion.empresaNif, e.sesion.empresaCodigoPostal, e.sesion.empresaMunicipio, e.sesion.historialFiscal),
                        uuidCorregir
                    )
                }
                val corregia = uuidCorregir != null
                val cerrarRevision = {
                    vmRevision.liberar()
                    capturaNueva = null
                    uuidCorregir = null
                    revisionId = null
                }
                RevisionScreen(
                    vmRevision,
                    onCerrar = cerrarRevision,
                    onGuardado = {
                        cerrarRevision()
                        vm.mostrarAviso(
                            if (corregia) "Documento corregido. Se volverá a enviar al servidor."
                            else "Documento guardado en el dispositivo. Pendiente de enviar al servidor."
                        )
                    }
                )
            } else DocumentosScreen(
                viewModel = vm,
                sesion = e.sesion,
                onCaptura = { captura ->
                    capturaNueva = captura
                    revisionId = UUID.randomUUID().toString()
                },
                administracion = { pantalla, onVolver ->
                    PantallaAdministracion(contenedor, pantalla, e.sesion.email, e.sesion.esAdmin, e.sesion.empresaNif, onVolver)
                }
            ) { doc, onVolver, modifier ->
                // Un ViewModel por documento (y por usuario), identificado por su uuid porque
                // un documento guardado sin conexión aún no tiene id del servidor.
                val vmDetalle = viewModel(key = "detalle-${e.sesion.email}-${doc.uuid}") {
                    DetalleViewModel(doc.uuid, contenedor.documentoRepository, contenedor.authRepository, contenedor.contexto)
                }
                DetalleScreen(
                    viewModel = vmDetalle,
                    esAdmin = e.sesion.esAdmin,
                    onVolver = onVolver,
                    onEstadoCambiado = {},   // el listado se actualiza solo desde la copia local
                    onCorregir = { uuid ->
                        uuidCorregir = uuid
                        revisionId = UUID.randomUUID().toString()
                    },
                    onDescartado = {
                        vm.seleccionar(null)
                        vm.mostrarAviso("Documento descartado")
                    },
                    modifier = modifier
                )
            }
        }
    }
}

/**
 * Pantallas de administración (se abren desde el menú del círculo del usuario).
 * Crea el ViewModel de cada una; la clave incluye el usuario para que, si entra
 * otro, nunca vea por un instante los datos del anterior.
 */
@Composable
private fun PantallaAdministracion(
    contenedor: AppContainer,
    pantalla: PantallaAdmin,
    email: String,
    esAdmin: Boolean,
    nifEmpresa: String,
    onVolver: () -> Unit
) {
    when (pantalla) {
        PantallaAdmin.USUARIOS -> {
            val vm = viewModel(key = "usuarios-$email") {
                UsuariosViewModel(contenedor.usuarioRepository, contenedor.authRepository, email)
            }
            UsuariosScreen(vm, onVolver)
        }
        PantallaAdmin.EMPRESA -> {
            val vm = viewModel(key = "empresa-$email") { EmpresaViewModel(contenedor.empresaRepository, contenedor.authRepository) }
            EmpresaScreen(
                viewModel = vm,
                crearCambioFiscal = { empresa ->
                    CambioFiscalViewModel(contenedor.empresaRepository, contenedor.authRepository, Municipios(contenedor.contexto), empresa)
                },
                onVolver = onVolver
            )
        }
        PantallaAdmin.PROVEEDORES -> {
            val vm = viewModel(key = "proveedores-$email") {
                ProveedoresViewModel(contenedor.proveedorRepository, contenedor.authRepository, esAdmin, nifEmpresa)
            }
            ProveedoresScreen(vm, onVolver)
        }
        PantallaAdmin.PASSWORD -> {
            val vm = viewModel(key = "password-$email") { CambiarPasswordViewModel(contenedor.usuarioRepository, contenedor.authRepository) }
            CambiarPasswordScreen(vm, onVolver)
        }
    }
}
