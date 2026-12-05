package com.tufactuscan.app.ui.documentos

import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tufactuscan.app.data.remote.dto.DocumentoResumenDto
import com.tufactuscan.app.data.sesion.Sesion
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
 * - Móvil: solo la lista (el detalle completo llega en el bloque A2).
 * El botón «Escanear» se activará en el bloque A3.
 */
@Composable
fun DocumentosScreen(viewModel: DocumentosViewModel, sesion: Sesion) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val avisos = remember { SnackbarHostState() }
    val ambito = rememberCoroutineScope()
    val proximamente: () -> Unit = {
        ambito.launch { avisos.showSnackbar("El escáner estará disponible en el bloque A3") }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(avisos) },
        containerColor = MaterialTheme.colorScheme.background
    ) { relleno ->
        Column(Modifier.padding(relleno).fillMaxSize()) {
            BarraSuperior(sesion, onEscanear = proximamente, onCerrarSesion = viewModel::cerrarSesion)
            DisenoAdaptable { esTablet ->
                if (esTablet) {
                    Row(Modifier.fillMaxSize()) {
                        PanelLista(estado, viewModel, Modifier.width(440.dp).fillMaxHeight())
                        PanelDetalle(estado.seleccionado, Modifier.weight(1f).fillMaxHeight())
                    }
                } else {
                    PanelLista(estado, viewModel, Modifier.fillMaxSize())
                }
            }
        }
    }
}

/** Barra superior estilo Microsoft 365: logo, empresa, usuario y acciones. */
@Composable
private fun BarraSuperior(sesion: Sesion, onEscanear: () -> Unit, onCerrarSesion: () -> Unit) {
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
        Button(onClick = onEscanear, shape = MaterialTheme.shapes.small) { Text("Escanear") }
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

/** Columna derecha (solo tablet): resumen del documento seleccionado. */
@Composable
private fun PanelDetalle(doc: DocumentoResumenDto?, modifier: Modifier) {
    Box(modifier.padding(20.dp)) {
        if (doc == null) {
            Centrado {
                Text("Selecciona un documento de la lista para ver su detalle",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return@Box
        }
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text("${if (doc.tipo == "FACTURA") "FACTURA" else "ALBARÁN"} · ${doc.numero ?: "Sin número"}",
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(doc.proveedorNombre ?: "Sin proveedor", style = MaterialTheme.typography.titleLarge)
                    }
                    EtiquetaEstado(doc.estado)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Dato("Fecha", Formato.fecha(doc.fechaEmision), Modifier.weight(1f))
                    Dato("Total", Formato.euros(doc.total), Modifier.weight(1f), destacado = true)
                }
                when {
                    doc.tipo == "FACTURA" && doc.numAlbaranes > 0 ->
                        Text("Agrupa ${doc.numAlbaranes} albarán(es) vinculados", style = MaterialTheme.typography.bodyMedium)
                    doc.facturaNumero != null ->
                        Text("Vinculado a la factura ${doc.facturaNumero}", style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(4.dp))
                Text("La imagen, las líneas y las acciones del documento se añaden en el bloque A2.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Recuadro con una etiqueta pequeña y un valor. */
@Composable
private fun Dato(etiqueta: String, valor: String, modifier: Modifier, destacado: Boolean = false) {
    Column(
        modifier
            .background(if (destacado) IndigoSuave else MaterialTheme.colorScheme.background, RoundedCornerShape(10.dp))
            .padding(12.dp)
    ) {
        Text(etiqueta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(valor, style = MaterialTheme.typography.titleMedium)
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
