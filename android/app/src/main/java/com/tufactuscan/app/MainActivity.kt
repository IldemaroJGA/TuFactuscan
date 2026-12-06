package com.tufactuscan.app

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
 * - Con sesión: el listado de documentos.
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
            // viewModel { ... } crea el ViewModel una vez y lo conserva al girar la pantalla
            val vm = viewModel { LoginViewModel(contenedor.authRepository) }
            LoginScreen(vm)
        }
        is EstadoSesion.Activa -> {
            // La clave incluye el usuario: si se cierra sesión y entra otro, se crea un ViewModel nuevo
            // y nunca se ven por un instante los documentos del usuario anterior.
            val vm = viewModel(key = "documentos-${e.sesion.email}") {
                DocumentosViewModel(contenedor.documentoRepository, contenedor.authRepository)
            }
            // Revisión de un documento recién escaneado. revisionId identifica cada escaneo y
            // sobrevive al giro de pantalla; la captura solo hace falta para crear su ViewModel.
            var revisionId by rememberSaveable { mutableStateOf<String?>(null) }
            var capturaNueva by remember { mutableStateOf<Captura?>(null) }

            val idRevision = revisionId
            if (idRevision != null) {
                val vmRevision = viewModel(key = "revision-$idRevision") {
                    RevisionViewModel(capturaNueva, contenedor.contexto, contenedor.proveedorRepository, contenedor.authRepository)
                }
                RevisionScreen(vmRevision, onCerrar = {
                    vmRevision.liberar()
                    capturaNueva = null
                    revisionId = null
                })
            } else DocumentosScreen(
                viewModel = vm,
                sesion = e.sesion,
                onCaptura = { captura ->
                    capturaNueva = captura
                    revisionId = UUID.randomUUID().toString()
                }
            ) { doc, onVolver, modifier ->
                // Un ViewModel por documento (y por usuario): al volver a un documento ya abierto
                // se reutiliza y no se descarga otra vez.
                val vmDetalle = viewModel(key = "detalle-${e.sesion.email}-${doc.id}") {
                    DetalleViewModel(doc.id, contenedor.documentoRepository, contenedor.authRepository)
                }
                DetalleScreen(
                    viewModel = vmDetalle,
                    esAdmin = e.sesion.esAdmin,
                    onVolver = onVolver,
                    onEstadoCambiado = vm::cargar,   // refresca la etiqueta de estado en el listado
                    modifier = modifier
                )
            }
        }
    }
}
