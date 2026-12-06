package com.tufactuscan.app.ui.documentos

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tufactuscan.app.data.remote.dto.DocumentoResumenDto
import com.tufactuscan.app.data.sesion.Sesion
import com.tufactuscan.app.escaner.Captura
import com.tufactuscan.app.escaner.rememberEscaner
import com.tufactuscan.app.escaner.rememberSelectorPdf
import com.tufactuscan.app.ui.comun.DisenoAdaptable
import com.tufactuscan.app.ui.comun.EtiquetaEstado
import com.tufactuscan.app.ui.comun.Logo
import com.tufactuscan.app.ui.theme.IndigoOscuro
import com.tufactuscan.app.ui.theme.IndigoSuave
import com.tufactuscan.app.util.Formato
import kotlinx.coroutines.launch

/**
 * Pantalla principal: listado de facturas y albaranes de la empresa.
 *
 * Uso: se muestra cuando hay sesión. Es adaptable, como en los bocetos:
 * - Tablet: la lista a la izquierda y el documento seleccionado a la derecha.
 * - Móvil: la lista; al tocar un documento, su detalle ocupa toda la pantalla
 *   (la flecha o el botón «atrás» del sistema vuelven a la lista).
 * [detalle] dibuja el detalle de un documento; lo aporta MainActivity, que es
 * quien crea los ViewModels. Su segundo parámetro es la acción de volver
 * (null en tablet, donde no hace falta). El botón «Escanear» abre un menú
 * con «Escanear documento» y «Subir PDF»; lo capturado se entrega a [onCaptura].
 */
@Composable
fun DocumentosScreen(
    viewModel: DocumentosViewModel,
    sesion: Sesion,
    onCaptura: (Captura) -> Unit,
    detalle: @Composable (doc: DocumentoResumenDto, onVolver: (() -> Unit)?, modifier: Modifier) -> Unit
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val avisos = remember { SnackbarHostState() }
    val ambito = rememberCoroutineScope()
    val escanear = rememberEscaner(onCaptura = onCaptura, onError = { mensaje -> ambito.launch { avisos.showSnackbar(mensaje) } })
    val subirPdf = rememberSelectorPdf(onCaptura)

    Scaffold(
        snackbarHost = { SnackbarHost(avisos) },
        containerColor = MaterialTheme.colorScheme.background
    ) { relleno ->
        Column(Modifier.padding(relleno).fillMaxSize()) {
            BarraSuperior(sesion, onEscanear = escanear, onSubirPdf = subirPdf, onCerrarSesion = viewModel::cerrarSesion)
            DisenoAdaptable { esTablet ->
                val seleccionado = estado.seleccionado
                if (esTablet) {
                    Row(Modifier.fillMaxSize()) {
                        PanelLista(estado, viewModel, Modifier.width(440.dp).fillMaxHeight())
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        if (seleccionado != null) {
                            detalle(seleccionado, null, Modifier.weight(1f).fillMaxHeight())
                        } else {
                            Box(Modifier.weight(1f).fillMaxHeight()) {
                                Centrado {
                                    Text("Selecciona un documento de la lista para ver su detalle",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                } else if (seleccionado != null) {
                    // El botón «atrás» del sistema cierra el detalle en lugar de salir de la app
                    BackHandler { viewModel.seleccionar(null) }
                    detalle(seleccionado, { viewModel.seleccionar(null) }, Modifier.fillMaxSize())
                } else {
                    PanelLista(estado, viewModel, Modifier.fillMaxSize())
                }
            }
        }
    }
}

/** Barra superior estilo Microsoft 365: logo, empresa, usuario y acciones. */
@Composable
private fun BarraSuperior(sesion: Sesion, onEscanear: () -> Unit, onSubirPdf: () -> Unit, onCerrarSesion: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Logo()
        Text(
            sesion.empresaNombre,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        // Botón principal con menú: escanear con la cámara o subir un PDF que ya se tiene
        Box {
            var menuAbierto by remember { mutableStateOf(false) }
            Button(onClick = { menuAbierto = true }, shape = MaterialTheme.shapes.small) {
                Text("Escanear")
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(expanded = menuAbierto, onDismissRequest = { menuAbierto = false }) {
                DropdownMenuItem(
                    text = { Text("Escanear documento") },
                    onClick = { menuAbierto = false; onEscanear() }
                )
                DropdownMenuItem(
                    text = { Text("Subir PDF") },
                    onClick = { menuAbierto = false; onSubirPdf() }
                )
            }
        }
        // Iniciales del usuario en un círculo
        Box(
            Modifier.size(36.dp).background(MaterialTheme.colorScheme.onBackground, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(iniciales(sesion.nombre), color = Color.White, style = MaterialTheme.typography.labelMedium)
        }
        // Cerrar sesión: icono estándar de "salir" (ocupa menos que el texto y no se corta en móvil).
        // contentDescription lo lee TalkBack para usuarios con lector de pantalla.
        IconButton(onClick = onCerrarSesion) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                contentDescription = "Cerrar sesión",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** Columna con el buscador, los filtros y la lista de documentos. */
@Composable
private fun PanelLista(estado: DocumentosUiState, viewModel: DocumentosViewModel, modifier: Modifier) {
    Column(modifier.background(MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Documentos", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text("${estado.documentos.size} en total", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedTextField(
                value = estado.busqueda,
                onValueChange = viewModel::cambiarBusqueda,
                placeholder = { Text("Buscar por número de documento") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            // En pantallas estrechas los filtros se desplazan en horizontal en lugar de partirse
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Filtro.entries.forEach { f ->
                    FilterChip(
                        selected = estado.filtro == f,
                        onClick = { viewModel.cambiarFiltro(f) },
                        label = { Text(f.etiqueta) }
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        when {
            estado.cargando && estado.documentos.isEmpty() -> Centrado { CircularProgressIndicator() }
            estado.error != null && estado.documentos.isEmpty() -> Centrado {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(estado.error ?: "", color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = viewModel::cargar) { Text("Reintentar") }
                }
            }
            estado.documentos.isEmpty() -> Centrado {
                Text("No hay documentos con estos filtros", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            else -> LazyColumn(Modifier.fillMaxSize()) {
                items(estado.documentos, key = { it.id }) { doc ->
                    FilaDocumento(doc, seleccionado = doc.id == estado.seleccionado?.id) {
                        viewModel.seleccionar(doc)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

/** Una fila de la lista: icono de tipo, proveedor, número, fecha, total y estado. */
@Composable
private fun FilaDocumento(doc: DocumentoResumenDto, seleccionado: Boolean, onClick: () -> Unit) {
    val esFactura = doc.tipo == "FACTURA"
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (seleccionado) IndigoSuave.copy(alpha = 0.6f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.size(42.dp).background(
                if (esFactura) IndigoSuave else MaterialTheme.colorScheme.background, RoundedCornerShape(10.dp)
            ),
            contentAlignment = Alignment.Center
        ) {
            Text(if (esFactura) "FAC" else "ALB", style = MaterialTheme.typography.labelMedium,
                color = if (esFactura) IndigoOscuro else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.weight(1f)) {
            Text(doc.proveedorNombre ?: "Sin proveedor", style = MaterialTheme.typography.titleMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${doc.numero ?: "Sin número"} · ${Formato.fecha(doc.fechaEmision)}",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(Formato.euros(doc.total), fontWeight = FontWeight.Bold)
            EtiquetaEstado(doc.estado)
        }
    }
}

/** Centra su contenido en todo el espacio disponible. */
@Composable
private fun Centrado(contenido: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) { contenido() }
}

/** "Ildemaro Gotera" -> "IG". */
private fun iniciales(nombre: String): String =
    nombre.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }
