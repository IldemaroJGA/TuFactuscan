package com.tufactuscan.app.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tufactuscan.app.data.remote.dto.UsuarioAdminDto
import com.tufactuscan.app.ui.comun.ListaDetalle
import com.tufactuscan.app.ui.theme.IndigoOscuro
import com.tufactuscan.app.ui.theme.IndigoSuave
import com.tufactuscan.app.ui.theme.PagadoFondo
import com.tufactuscan.app.ui.theme.PagadoTexto

/**
 * Pantalla «Usuarios» (solo administrador).
 *
 * Uso: se abre desde el menú del círculo del usuario; [onVolver] vuelve a los
 * documentos. Lista los usuarios con su rol y si están desactivados; «Nuevo
 * empleado» abre la ficha de alta y tocar un usuario, su ficha de edición.
 * En tablet horizontal, lista y ficha en dos columnas; en tablet vertical y
 * móvil, la ficha entra deslizándose (como los documentos).
 */
@Composable
fun UsuariosScreen(viewModel: UsuariosViewModel, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val avisos = remember { SnackbarHostState() }
    // Cada vez que se abre la pantalla se descarga la lista actualizada
    LaunchedEffect(Unit) { viewModel.cargar() }

    LaunchedEffect(estado.aviso) {
        estado.aviso?.let {
            avisos.showSnackbar(it)
            viewModel.avisoMostrado()
        }
    }

    val fichaUsuario = (estado.ficha as? FichaUsuario.Existente)?.usuario
    if (estado.confirmarDesactivar && fichaUsuario != null) {
        DialogoConfirmar(
            titulo = "Desactivar usuario",
            texto = "${fichaUsuario.nombreCompleto} dejará de poder acceder a TuFactuScan al momento, también si tiene la sesión abierta. " +
                "No se borra: sus documentos siguen a su nombre y puedes reactivarlo cuando quieras.",
            textoConfirmar = "Desactivar",
            onConfirmar = viewModel::confirmarDesactivar,
            onCancelar = viewModel::cancelarDesactivar
        )
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            CabeceraAdmin("Usuarios", "Documentos", onVolver) {
                Text("${estado.usuarios.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ListaDetalle(
                seleccionado = estado.ficha,
                clave = { f -> if (f is FichaUsuario.Existente) f.usuario.id else "nuevo" },
                onVolver = viewModel::cerrarFicha,
                lista = { m -> ListaUsuarios(estado, viewModel, m) },
                detalle = { ficha, volver, m -> FichaUsuarioPanel(estado, ficha, viewModel, volver, m) },
                vacio = { m -> PanelVacio("Elige un usuario de la lista o da de alta un empleado nuevo", m) }
            )
        }
        SnackbarHost(avisos, Modifier.align(Alignment.BottomCenter))
    }
}

/** Lista de usuarios y, fijo abajo, el botón «Nuevo empleado». */
@Composable
private fun ListaUsuarios(estado: UsuariosUiState, vm: UsuariosViewModel, modifier: Modifier) {
    Column(modifier.background(MaterialTheme.colorScheme.background)) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when {
                estado.cargando && estado.usuarios.isEmpty() -> item { Cargando(Modifier.fillMaxWidth().padding(32.dp)) }
                estado.error != null && estado.usuarios.isEmpty() -> item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextoError(estado.error)
                        OutlinedButton(onClick = vm::cargar) { Text("Reintentar") }
                    }
                }
                else -> items(estado.usuarios, key = { it.id }) { u ->
                    val elegido = (estado.ficha as? FichaUsuario.Existente)?.usuario?.id == u.id
                    FilaUsuario(u, esUnoMismo = vm.esUnoMismo(u), elegido = elegido) { vm.abrir(u) }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(Modifier.background(MaterialTheme.colorScheme.surface).padding(12.dp)) {
            BotonPrincipal("Nuevo empleado", enviando = false, onClick = vm::nuevo)
        }
    }
}

/** Tarjeta de un usuario: nombre, correo y etiqueta de rol o «Desactivado». */
@Composable
private fun FilaUsuario(u: UsuarioAdminDto, esUnoMismo: Boolean, elegido: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (elegido) IndigoSuave else MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                u.nombreCompleto + if (esUnoMismo) " (tú)" else "",
                style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (u.activo) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(u.email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        when {
            !u.activo -> Etiqueta("Desactivado", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
            u.rol == "ADMIN" -> Etiqueta("Admin", IndigoSuave, IndigoOscuro)
            else -> Etiqueta("Empleado", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Etiqueta(texto: String, fondo: Color, color: Color) {
    Text(
        texto, style = MaterialTheme.typography.labelMedium, color = color,
        modifier = Modifier.background(fondo, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

/**
 * Ficha de un usuario: alta (con correo y contraseña inicial) o edición
 * (nombre, apellidos y rol). Desde la edición se desactiva o se reactiva.
 * En la ficha propia, el rol y la desactivación están bloqueados.
 */
@Composable
private fun FichaUsuarioPanel(
    estado: UsuariosUiState,
    ficha: FichaUsuario,
    vm: UsuariosViewModel,
    onVolver: (() -> Unit)?,
    modifier: Modifier
) {
    val f = estado.formulario
    val e = estado.errores
    val existente = (ficha as? FichaUsuario.Existente)?.usuario
    val propio = existente != null && vm.esUnoMismo(existente)

    Column(modifier.background(MaterialTheme.colorScheme.background)) {
        CabeceraAdmin(existente?.nombreCompleto ?: "Nuevo empleado", "Usuarios", onVolver)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TarjetaAdmin(titulo = "Datos del usuario") {
                CampoAdmin("Nombre", f.nombre, e["nombre"], mayusculas = true) { v -> vm.editar("nombre") { copy(nombre = v) } }
                CampoAdmin("Apellidos (opcional)", f.apellidos, e["apellidos"], mayusculas = true) { v -> vm.editar("apellidos") { copy(apellidos = v) } }
                if (existente == null) {
                    CampoAdmin("Correo electrónico", f.email, e["email"], teclado = KeyboardType.Email,
                        ayuda = "Será su usuario para iniciar sesión") { v -> vm.editar("email") { copy(email = v.trim()) } }
                    CampoAdmin("Contraseña inicial", f.password, e["password"], teclado = KeyboardType.Password, oculto = true,
                        ayuda = "Mínimo 8 caracteres, con una letra y un número. Podrá cambiarla después") { v ->
                        vm.editar("password") { copy(password = v) }
                    }
                } else {
                    CampoAdmin("Correo electrónico", f.email, null, soloLectura = true,
                        ayuda = "El correo no se puede cambiar: es con el que inicia sesión") {}
                }
            }

            TarjetaAdmin(titulo = "Rol", subtitulo = "El administrador gestiona usuarios, datos de la empresa y estados de los documentos") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = f.rol == "ADMIN", enabled = !propio,
                        onClick = { vm.editar("rol") { copy(rol = "ADMIN") } }, label = { Text("Administrador") })
                    FilterChip(selected = f.rol == "EMPLEADO", enabled = !propio,
                        onClick = { vm.editar("rol") { copy(rol = "EMPLEADO") } }, label = { Text("Empleado") })
                }
                if (propio) {
                    Text("Es tu usuario: no puedes quitarte el rol de administrador ni desactivarte, para que la empresa no se quede sin administrador.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (existente != null) {
                    val (texto, fondo, color) = if (existente.activo) Triple("Usuario activo", PagadoFondo, PagadoTexto)
                    else Triple("Usuario desactivado: no puede acceder", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
                    AvisoAdmin(texto, fondo, color)
                }
            }

            estado.errorGeneral?.let { TextoError(it) }
            BotonPrincipal(if (existente == null) "Dar de alta" else "Guardar cambios", estado.enviando, vm::guardar)
            if (existente != null && !propio) {
                if (existente.activo) BotonPeligro("Desactivar usuario", enabled = !estado.enviando, onClick = vm::pedirDesactivar)
                else OutlinedButton(onClick = vm::reactivar, enabled = !estado.enviando, shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()) { Text("Reactivar usuario", fontWeight = FontWeight.Medium) }
            }
        }
    }
}
