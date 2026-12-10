package com.tufactuscan.app.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tufactuscan.app.data.remote.dto.ProveedorDto
import com.tufactuscan.app.ui.comun.ListaDetalle
import com.tufactuscan.app.ui.theme.IndigoSuave

/**
 * Pantalla «Proveedores» (todos los usuarios).
 *
 * Uso: se abre desde el menú del círculo del usuario; [onVolver] vuelve a los
 * documentos. Lista con buscador por nombre o NIF (funciona sin conexión),
 * «Nuevo proveedor» y la ficha de cada proveedor para editarlo. Solo el
 * administrador ve el botón de borrar. En tablet horizontal, lista y ficha en
 * dos columnas; en tablet vertical y móvil, la ficha entra deslizándose.
 */
@Composable
fun ProveedoresScreen(viewModel: ProveedoresViewModel, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val avisos = remember { SnackbarHostState() }
    // Cada vez que se abre la pantalla se actualiza la copia local desde el servidor
    LaunchedEffect(Unit) { viewModel.actualizar() }

    LaunchedEffect(estado.aviso) {
        estado.aviso?.let {
            avisos.showSnackbar(it)
            viewModel.avisoMostrado()
        }
    }

    val abierto = (estado.ficha as? FichaProveedor.Existente)?.proveedor
    if (estado.confirmarBorrar && abierto != null) {
        DialogoConfirmar(
            titulo = "Borrar proveedor",
            texto = "Se borrará ${abierto.nombre}. Sus documentos no se borran: quedarán sin proveedor asignado. Esta acción no se puede deshacer.",
            textoConfirmar = "Borrar",
            onConfirmar = viewModel::confirmarBorrar,
            onCancelar = viewModel::cancelarBorrar
        )
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.fillMaxSize()) {
            CabeceraAdmin("Proveedores", "Documentos", onVolver) {
                Text("${estado.proveedores.size}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ListaDetalle(
                seleccionado = estado.ficha,
                clave = { f -> if (f is FichaProveedor.Existente) f.proveedor.id else "nuevo" },
                onVolver = viewModel::cerrarFicha,
                lista = { m -> ListaProveedores(estado, viewModel, m) },
                detalle = { ficha, volver, m -> FichaProveedorPanel(estado, ficha, viewModel, volver, m) },
                vacio = { m -> PanelVacio("Elige un proveedor de la lista o da de alta uno nuevo", m) }
            )
        }
        SnackbarHost(avisos, Modifier.align(Alignment.BottomCenter))
    }
}

/** Buscador, lista y, fijo abajo, el botón «Nuevo proveedor». */
@Composable
private fun ListaProveedores(estado: ProveedoresUiState, vm: ProveedoresViewModel, modifier: Modifier) {
    Column(modifier.background(MaterialTheme.colorScheme.background)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = estado.busqueda,
                onValueChange = vm::buscar,
                placeholder = { Text("Buscar por nombre o NIF") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (estado.sinConexion) {
                AvisoAdmin("Sin conexión: se muestran los proveedores guardados en el dispositivo. Para hacer cambios necesitas conexión.",
                    MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (estado.proveedores.isEmpty()) item {
                if (estado.actualizando) Cargando(Modifier.fillMaxWidth().padding(32.dp))
                else Text(
                    if (estado.busqueda.isBlank()) "Todavía no hay proveedores" else "Ningún proveedor coincide con «${estado.busqueda}»",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp)
                )
            }
            items(estado.proveedores, key = { it.id }) { p ->
                val elegido = (estado.ficha as? FichaProveedor.Existente)?.proveedor?.id == p.id
                FilaProveedor(p, elegido) { vm.abrir(p) }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Box(Modifier.background(MaterialTheme.colorScheme.surface).padding(12.dp)) {
            BotonPrincipal("Nuevo proveedor", enviando = false, onClick = vm::nuevo)
        }
    }
}

/** Tarjeta de un proveedor: nombre y, debajo, NIF y correo o teléfono. */
@Composable
private fun FilaProveedor(p: ProveedorDto, elegido: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(if (elegido) IndigoSuave else MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(p.nombre, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val detalle = listOfNotNull(p.nif, p.email ?: p.telefono).joinToString(" · ")
        if (detalle.isNotBlank()) {
            Text(detalle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Ficha de alta o edición de un proveedor. Borrar solo lo ve el administrador. */
@Composable
private fun FichaProveedorPanel(
    estado: ProveedoresUiState,
    ficha: FichaProveedor,
    vm: ProveedoresViewModel,
    onVolver: (() -> Unit)?,
    modifier: Modifier
) {
    val f = estado.formulario
    val e = estado.errores
    val existente = (ficha as? FichaProveedor.Existente)?.proveedor

    Column(modifier.background(MaterialTheme.colorScheme.background)) {
        CabeceraAdmin(existente?.nombre ?: "Nuevo proveedor", "Proveedores", onVolver)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TarjetaAdmin(titulo = "Datos del proveedor", subtitulo = "Quien emite las facturas y albaranes a tu empresa") {
                CampoAdmin("Nombre o razón social", f.nombre, e["nombre"], mayusculas = true) { v -> vm.editar("nombre") { copy(nombre = v) } }
                CampoAdmin("NIF / CIF (opcional)", f.nif, e["nif"],
                    ayuda = "Con el NIF, la app reconoce al proveedor al escanear sus facturas") { v ->
                    vm.editar("nif") { copy(nif = v.uppercase()) }
                }
                CampoAdmin("Correo electrónico (opcional)", f.email, e["email"], teclado = KeyboardType.Email) { v -> vm.editar("email") { copy(email = v.trim()) } }
                CampoAdmin("Teléfono (opcional)", f.telefono, e["telefono"], teclado = KeyboardType.Phone) { v -> vm.editar("telefono") { copy(telefono = v) } }
                CampoAdmin("Dirección (opcional)", f.direccion, e["direccion"], mayusculas = true) { v -> vm.editar("direccion") { copy(direccion = v) } }
            }
            estado.errorGeneral?.let { TextoError(it) }
            BotonPrincipal(if (existente == null) "Dar de alta" else "Guardar cambios", estado.enviando, vm::guardar)
            if (existente != null && vm.esAdmin) {
                BotonPeligro("Borrar proveedor", enabled = !estado.enviando, onClick = vm::pedirBorrar)
            }
        }
    }
}
