package com.tufactuscan.app.ui.detalle

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tufactuscan.app.data.local.EstadoSync
import com.tufactuscan.app.data.remote.dto.DocumentoDetalleDto
import com.tufactuscan.app.data.remote.dto.LineaDto
import com.tufactuscan.app.data.remote.dto.DocumentoResumenDto
import com.tufactuscan.app.ui.comun.DisenoAdaptable
import com.tufactuscan.app.ui.comun.EtiquetaEstado
import com.tufactuscan.app.ui.theme.IndigoOscuro
import com.tufactuscan.app.ui.theme.IndigoSuave
import com.tufactuscan.app.ui.theme.PendienteFondo
import com.tufactuscan.app.ui.theme.PendienteTexto
import com.tufactuscan.app.util.Formato
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.tufactuscan.app.data.local.SIN_ID

/** Estados que puede elegir un ADMIN, con el texto que se muestra en cada botón. */
private val ESTADOS = listOf("PENDIENTE" to "Pendiente", "REVISADO" to "Revisado", "PAGADO" to "Pagado")

/**
 * Detalle completo de una factura o un albarán.
 *
 * Uso: en tablet se dibuja en la columna derecha del listado (sin botón de
 * volver); en móvil ocupa toda la pantalla y [onVolver] vuelve a la lista.
 * [onEstadoCambiado] avisa al listado para que refresque la etiqueta de estado.
 * Solo un ADMIN ve el selector de estado, y cada cambio pide confirmación.
 * Un documento rechazado que solo está en el dispositivo muestra «Corregir y
 * reenviar» ([onCorregir] abre la revisión con sus datos) y «Descartar»
 * (pide confirmación; [onDescartado] vuelve a la lista).
 * La tarjeta «Documento original» muestra las páginas o el PDF.
 * En una factura ya enviada, un ADMIN puede vincular albaranes del mismo
 * proveedor y quitarlos (con confirmación); necesita conexión.
 */
@Composable
fun DetalleScreen(
    viewModel: DetalleViewModel,
    esAdmin: Boolean,
    onVolver: (() -> Unit)?,
    onEstadoCambiado: () -> Unit,
    onCorregir: (uuid: String) -> Unit,
    onDescartado: () -> Unit,
    modifier: Modifier = Modifier
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val doc = estado.documento
    // Estado que el ADMIN ha tocado y está pendiente de confirmar (null = no hay diálogo abierto)
    var estadoPorConfirmar by remember { mutableStateOf<String?>(null) }
    var confirmarDescarte by remember { mutableStateOf(false) }

    if (doc != null && confirmarDescarte) {
        AlertDialog(
            onDismissRequest = { confirmarDescarte = false },
            title = { Text("Descartar documento") },
            text = {
                Text("Se borrará de este dispositivo ${nombreTipo(doc.tipo).lowercase()} ${doc.numero ?: "sin número"} " +
                    "con sus páginas o su PDF. No se ha enviado al servidor, así que no se podrá recuperar.")
            },
            confirmButton = {
                Button(
                    onClick = { confirmarDescarte = false; viewModel.descartar(onDescartado) },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Descartar") }
            },
            dismissButton = { TextButton(onClick = { confirmarDescarte = false }) { Text("Cancelar") } }
        )
    }

    // Vinculación de albaranes: selector y confirmación al quitar
    if (doc != null) {
        estado.selector?.let { sel ->
            VincularAlbaranes(
                factura = doc, selector = sel,
                onMarcar = viewModel::marcar, onVincular = viewModel::vincular, onCerrar = viewModel::cerrarVincular
            )
        }
        estado.quitando?.let { a ->
            AlertDialog(
                onDismissRequest = viewModel::cancelarQuitar,
                title = { Text("Quitar albarán") },
                text = {
                    Text("El albarán ${a.numero ?: "sin número"} (${Formato.euros(a.total)}) dejará de estar incluido en la " +
                        "factura ${doc.numero ?: "sin número"}. El albarán no se borra y se podrá volver a vincular.")
                },
                confirmButton = {
                    Button(
                        onClick = viewModel::confirmarQuitar,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) { Text("Quitar") }
                },
                dismissButton = { TextButton(onClick = viewModel::cancelarQuitar) { Text("Cancelar") } }
            )
        }
    }

    if (doc != null) {
        estadoPorConfirmar?.let { nuevo ->
            ConfirmarCambioEstado(
                doc = doc,
                nuevo = nuevo,
                onConfirmar = {
                    estadoPorConfirmar = null
                    viewModel.cambiarEstado(nuevo, onEstadoCambiado)
                },
                onCancelar = { estadoPorConfirmar = null }
            )
        }
    }

    Column(modifier.background(MaterialTheme.colorScheme.background)) {
        if (onVolver != null) BarraVolver(onVolver)
        when {
            estado.cargando && doc == null -> Centrado { CircularProgressIndicator() }
            doc == null -> Centrado {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(estado.error ?: "No se ha podido cargar el documento", color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = viewModel::cargar) { Text("Reintentar") }
                }
            }
            else -> DisenoAdaptable { esTablet ->
                Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(if (esTablet) 20.dp else 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Cabecera(doc)
                    EstadoEnvio(doc, onCorregir = { onCorregir(doc.uuid) }, onDescartar = { confirmarDescarte = true })
                    Importes(doc, esTablet)
                    // El estado solo se puede cambiar cuando el documento ya está en el servidor
                    if (esAdmin && enviado(doc)) {
                        // Al tocar un estado no se guarda aún: se pide confirmación primero
                        SelectorEstado(doc.estado, estado.guardando, estado.aviso) { nuevo ->
                            if (nuevo != doc.estado) estadoPorConfirmar = nuevo
                        }
                    }
                    DocumentoOriginal(doc, estado, viewModel::reintentarOriginal)
                    Lineas(doc.lineas.orEmpty().sortedBy { it.orden }, esTablet)
                    Vinculos(
                        doc,
                        puedeEditar = esAdmin && enviado(doc),
                        mensaje = estado.mensajeVinculo,
                        error = estado.errorVinculo,
                        onVincular = viewModel::abrirVincular,
                        onQuitar = viewModel::pedirQuitar
                    )
                    OtrosDatos(doc)
                }
            }
        }
    }
}

/** Fila superior en móvil con la flecha para volver al listado. */
@Composable
private fun BarraVolver(onVolver: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onVolver) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver al listado")
        }
        Text("Documentos", style = MaterialTheme.typography.titleMedium)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** Tipo y número, proveedor con su NIF y la etiqueta de estado. */
@Composable
private fun Cabecera(doc: DocumentoDetalleDto) {
    Tarjeta {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text("${nombreTipo(doc.tipo)} · ${doc.numero ?: "Sin número"}",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(doc.proveedorNombre ?: "Sin proveedor", style = MaterialTheme.typography.titleLarge,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                doc.proveedorNif?.let {
                    Text("NIF $it", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            EtiquetaEstado(doc.estado)
        }
    }
}

/**
 * Aviso de envío: el documento está guardado en el móvil y aún no ha
 * llegado al servidor, o el servidor lo rechazó (con el motivo).
 */
@Composable
private fun EstadoEnvio(doc: DocumentoDetalleDto, onCorregir: () -> Unit, onDescartar: () -> Unit) {
    if (enviado(doc)) return
    val conError = doc.estadoSync == EstadoSync.ERROR
    Column(
        Modifier
            .fillMaxWidth()
            .background(if (conError) MaterialTheme.colorScheme.errorContainer else PendienteFondo, RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            if (conError) "No se ha podido enviar al servidor" else "Guardado en este dispositivo · pendiente de enviar",
            style = MaterialTheme.typography.titleMedium,
            color = if (conError) MaterialTheme.colorScheme.onErrorContainer else PendienteTexto
        )
        Text(
            if (conError) doc.mensajeSync ?: "Motivo desconocido"
            else "Se enviará automáticamente cuando haya conexión. Hasta entonces no se puede cambiar su estado.",
            style = MaterialTheme.typography.bodyMedium,
            color = if (conError) MaterialTheme.colorScheme.onErrorContainer else PendienteTexto
        )
        // Rechazado y solo en el dispositivo: se puede corregir o descartar
        if (conError && doc.id == SIN_ID) {
            Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onCorregir, shape = MaterialTheme.shapes.small, modifier = Modifier.weight(1f)) {
                    Text("Corregir y reenviar")
                }
                OutlinedButton(
                    onClick = onDescartar, shape = MaterialTheme.shapes.small, modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Descartar") }
            }
        }
    }
}

/**
 * Tarjeta «Documento original»: las páginas escaneadas o el PDF, a todo el
 * ancho. Si no estaba en el dispositivo se descarga una vez del servidor y
 * queda guardado para verlo sin conexión.
 */
@Composable
private fun DocumentoOriginal(doc: DocumentoDetalleDto, estado: DetalleUiState, onReintentar: () -> Unit) {
    val ficheros = doc.ficheros.orEmpty()
    if (ficheros.isEmpty()) return
    Tarjeta {
        Text(
            if (ficheros.any { it.pdf }) "Documento original (PDF)" else "Documento original (${ficheros.size} pág.)",
            style = MaterialTheme.typography.titleMedium
        )
        when {
            estado.cargandoOriginal -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text("Cargando el documento…", style = MaterialTheme.typography.bodyMedium)
            }
            estado.paginas.isEmpty() && estado.errorOriginal != null -> {
                Text("No se ha podido cargar: ${estado.errorOriginal}", color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = onReintentar) { Text("Reintentar") }
            }
        }
        estado.paginas.forEachIndexed { i, pagina ->
            if (estado.paginas.size > 1) {
                Text("Página ${i + 1} de ${estado.paginas.size}", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val imagen = remember(pagina) { pagina.asImageBitmap() }
            Image(
                bitmap = imagen, contentDescription = "Página ${i + 1} del documento original",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
            )
        }
        if (estado.paginas.isNotEmpty()) {
            Text("Guardado en este dispositivo · se ve sin conexión", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Indica si el documento ya está en el servidor (los que llegan del servidor no traen estadoSync). */
private fun enviado(doc: DocumentoDetalleDto): Boolean =
    doc.estadoSync == null || doc.estadoSync == EstadoSync.SINCRONIZADO

/**
 * Fecha y desglose de importes. En tablet van los cuatro en una fila;
 * en móvil, en dos filas de dos para que los importes no se corten.
 */
@Composable
private fun Importes(doc: DocumentoDetalleDto, esTablet: Boolean) {
    val fecha: @Composable (Modifier) -> Unit = { Dato("Fecha", Formato.fecha(doc.fechaEmision), it) }
    val base: @Composable (Modifier) -> Unit = { Dato("Base imponible", Formato.euros(doc.baseImponible), it) }
    val iva: @Composable (Modifier) -> Unit = { Dato("IVA", Formato.euros(doc.cuotaIva), it) }
    val total: @Composable (Modifier) -> Unit = { Dato("Total", Formato.euros(doc.total), it, destacado = true) }

    if (esTablet) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(fecha, base, iva, total).forEach { it(Modifier.weight(1f)) }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { fecha(Modifier.weight(1f)); base(Modifier.weight(1f)) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { iva(Modifier.weight(1f)); total(Modifier.weight(1f)) }
        }
    }
}

/** Botones para cambiar el estado (solo se muestran a un ADMIN). */
@Composable
private fun SelectorEstado(actual: String, guardando: Boolean, aviso: String?, onCambiar: (String) -> Unit) {
    Tarjeta {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Estado del documento", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (guardando) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ESTADOS.forEach { (valor, texto) ->
                FilterChip(
                    selected = actual == valor,
                    onClick = { onCambiar(valor) },
                    enabled = !guardando,
                    label = { Text(texto) }
                )
            }
        }
        aviso?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
    }
}

/**
 * Diálogo de confirmación del cambio de estado.
 *
 * Uso: evita cambios por un toque sin querer (frecuente en tablet). Muestra
 * el documento, su total y el estado actual y el nuevo, para que el ADMIN
 * sepa exactamente qué está confirmando.
 */
@Composable
private fun ConfirmarCambioEstado(doc: DocumentoDetalleDto, nuevo: String, onConfirmar: () -> Unit, onCancelar: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Cambiar estado") },
        text = {
            Text(
                "¿Cambiar ${nombreTipo(doc.tipo).lowercase()} ${doc.numero ?: "sin número"} " +
                    "(${Formato.euros(doc.total)}) de «${textoEstado(doc.estado)}» a «${textoEstado(nuevo)}»?"
            )
        },
        confirmButton = { Button(onClick = onConfirmar) { Text("Confirmar") } },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } }
    )
}

/**
 * Líneas del documento. En tablet se ven como una tabla con columnas;
 * en móvil cada línea ocupa dos renglones (concepto arriba, cálculo abajo).
 */
@Composable
private fun Lineas(lineas: List<LineaDto>, esTablet: Boolean) {
    Tarjeta {
        Text("Líneas (${lineas.size})", style = MaterialTheme.typography.titleMedium)
        if (lineas.isEmpty()) {
            Text("Este documento no tiene líneas de detalle.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Tarjeta
        }
        if (esTablet) {
            FilaTabla("Concepto", "Cant.", "Precio", "IVA", "Importe", cabecera = true)
            lineas.forEach { l ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                FilaTabla(l.descripcion ?: "—", Formato.numero(l.cantidad), Formato.euros(l.precioUnitario),
                    Formato.porcentaje(l.ivaPorcentaje), Formato.euros(l.importe))
            }
        } else {
            lineas.forEach { l ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(l.descripcion ?: "—", style = MaterialTheme.typography.bodyLarge)
                        Text("${Formato.numero(l.cantidad)} × ${Formato.euros(l.precioUnitario)} · IVA ${Formato.porcentaje(l.ivaPorcentaje)}",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(Formato.euros(l.importe), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** Una fila de la tabla de líneas (tablet). Los números van alineados a la derecha. */
@Composable
private fun FilaTabla(concepto: String, cantidad: String, precio: String, iva: String, importe: String, cabecera: Boolean = false) {
    val estilo = if (cabecera) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodyLarge
    val color = if (cabecera) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(concepto, style = estilo, color = color, modifier = Modifier.weight(3f))
        Text(cantidad, style = estilo, color = color, textAlign = TextAlign.End, modifier = Modifier.weight(0.8f))
        Text(precio, style = estilo, color = color, textAlign = TextAlign.End, modifier = Modifier.weight(1.3f))
        Text(iva, style = estilo, color = color, textAlign = TextAlign.End, modifier = Modifier.weight(0.8f))
        Text(importe, style = estilo, color = color, textAlign = TextAlign.End,
            fontWeight = if (cabecera) null else FontWeight.Bold, modifier = Modifier.weight(1.3f))
    }
}

/**
 * Relación factura–albaranes: los albaranes que agrupa una factura, o la
 * factura de un albarán. En una factura, si [puedeEditar] (ADMIN y factura ya
 * enviada), aparecen «Vincular albaranes» y «✕ Quitar» en cada albarán, y se
 * indica si la suma de los albaranes cuadra con el total.
 */
@Composable
private fun Vinculos(
    doc: DocumentoDetalleDto,
    puedeEditar: Boolean,
    mensaje: String?,
    error: String?,
    onVincular: () -> Unit,
    onQuitar: (DocumentoResumenDto) -> Unit
) {
    val albaranes = doc.albaranes.orEmpty()
    val esFactura = doc.tipo == "FACTURA"
    if (esFactura && albaranes.isEmpty() && !puedeEditar) return
    if (!esFactura && doc.facturaNumero == null) return
    Tarjeta {
        if (esFactura) {
            Text("Albaranes vinculados (${albaranes.size})", style = MaterialTheme.typography.titleMedium)
            if (albaranes.isEmpty()) {
                Text("Esta factura aún no tiene albaranes vinculados.", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            albaranes.forEach { a ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(a.numero ?: "Sin número", style = MaterialTheme.typography.bodyLarge)
                        Text(Formato.fecha(a.fechaEmision), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(Formato.euros(a.total), fontWeight = FontWeight.Bold)
                    if (puedeEditar) {
                        TextButton(onClick = { onQuitar(a) }) {
                            Text("✕ Quitar", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
            val totalFactura = doc.total
            if (albaranes.isNotEmpty() && totalFactura != null) AvisoCuadre(suma(albaranes), totalFactura)
            mensaje?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            error?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error) }
            if (puedeEditar) {
                if (doc.proveedorId == null) {
                    Text("Asigna un proveedor a la factura para poder vincular sus albaranes.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    OutlinedButton(onClick = onVincular, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                        Text("Vincular albaranes")
                    }
                }
            }
        } else {
            Text("Factura vinculada", style = MaterialTheme.typography.titleMedium)
            Text("Este albarán está incluido en la factura ${doc.facturaNumero}.", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Observaciones, ficheros adjuntos y quién registró el documento. */
@Composable
private fun OtrosDatos(doc: DocumentoDetalleDto) {
    val ficheros = doc.ficheros.orEmpty()
    Tarjeta {
        Text("Información", style = MaterialTheme.typography.titleMedium)
        Text(doc.observaciones?.takeIf { it.isNotBlank() } ?: "Sin observaciones",
            style = MaterialTheme.typography.bodyMedium,
            color = if (doc.observaciones.isNullOrBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
        Text(
            when {
                ficheros.isEmpty() -> "Sin imagen ni PDF adjunto"
                ficheros.any { it.pdf } -> "PDF adjunto (${ficheros.size} fichero/s)"
                else -> "${ficheros.size} página/s escaneada/s"
            },
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            if (doc.usuarioNombre.isNullOrBlank()) "Registrado el ${Formato.fecha(doc.creadoEn)}"
            else "Registrado por ${doc.usuarioNombre} el ${Formato.fecha(doc.creadoEn)}",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Tarjeta blanca con bordes redondeados, la base visual de todas las secciones. */
@Composable
private fun Tarjeta(contenido: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = contenido)
    }
}

/** Recuadro con una etiqueta pequeña y un valor (fecha, base, IVA, total). */
@Composable
private fun Dato(etiqueta: String, valor: String, modifier: Modifier, destacado: Boolean = false) {
    Column(
        modifier
            .background(if (destacado) IndigoSuave else MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Text(etiqueta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(valor, style = MaterialTheme.typography.titleMedium, maxLines = 1,
            color = if (destacado) IndigoOscuro else MaterialTheme.colorScheme.onSurface)
    }
}

/** Centra su contenido en todo el espacio disponible. */
@Composable
private fun Centrado(contenido: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) { contenido() }
}

/** "PAGADO" -> "Pagado": texto del estado tal como se muestra en los botones. */
private fun textoEstado(estado: String): String = ESTADOS.firstOrNull { it.first == estado }?.second ?: estado

/** "FACTURA" -> "FACTURA", "ALBARAN" -> "ALBARÁN" (con tilde para mostrarlo). */
private fun nombreTipo(tipo: String): String = if (tipo == "FACTURA") "FACTURA" else "ALBARÁN"
