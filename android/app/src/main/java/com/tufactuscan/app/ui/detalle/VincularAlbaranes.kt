package com.tufactuscan.app.ui.detalle

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tufactuscan.app.data.remote.dto.DocumentoDetalleDto
import com.tufactuscan.app.data.remote.dto.DocumentoResumenDto
import com.tufactuscan.app.ui.theme.PagadoFondo
import com.tufactuscan.app.ui.theme.PagadoTexto
import com.tufactuscan.app.ui.theme.PendienteFondo
import com.tufactuscan.app.ui.theme.PendienteTexto
import com.tufactuscan.app.util.Formato
import java.math.BigDecimal

/**
 * Selector «Vincular albaranes» de una factura (solo ADMIN).
 *
 * Uso: se abre desde la tarjeta «Albaranes vinculados» del detalle. Muestra
 * los albaranes del mismo proveedor que aún no están en ninguna factura y que
 * ya se han enviado al servidor, con una casilla cada uno. Mientras se marcan,
 * recalcula la suma (los ya vinculados más los elegidos) y la compara con el
 * total de la factura: si cuadra lo indica en verde y, si no, avisa en naranja
 * con la diferencia, pero no bloquea (puede faltar un albarán o haber portes).
 * [onVincular] envía los marcados; [onCerrar] cierra sin cambios.
 */
@Composable
fun VincularAlbaranes(
    factura: DocumentoDetalleDto,
    selector: SelectorAlbaranes,
    onMarcar: (Long) -> Unit,
    onVincular: () -> Unit,
    onCerrar: () -> Unit
) {
    val yaVinculados = suma(factura.albaranes.orEmpty())
    val seleccionados = suma(selector.candidatos.filter { it.id in selector.marcados })
    val total = yaVinculados + seleccionados
    val totalFactura = factura.total

    Dialog(onDismissRequest = onCerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxWidth(0.94f).widthIn(max = 640.dp).fillMaxHeight(0.9f)
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Cabecera: cerrar y título
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCerrar) { Icon(Icons.Filled.Close, contentDescription = "Cerrar sin vincular") }
                    Column {
                        Text("Vincular albaranes", style = MaterialTheme.typography.titleLarge)
                        Text("Factura ${factura.numero ?: "sin número"} · ${Formato.euros(totalFactura)}",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(
                    "Albaranes de ${factura.proveedorNombre ?: "este proveedor"} que aún no están en ninguna factura",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Lista con casillas
                LazyColumn(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                ) {
                    if (selector.candidatos.isEmpty()) item {
                        Text(
                            "No hay albaranes de este proveedor sin factura. Los que se hayan guardado sin conexión " +
                                "aparecerán cuando se envíen al servidor.",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                    items(selector.candidatos, key = { it.id }) { a ->
                        FilaAlbaran(a, marcado = a.id in selector.marcados, onMarcar = { onMarcar(a.id) })
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }

                // Suma y comparación con la factura
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(12.dp))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    LineaSuma("Ya vinculados", Formato.euros(yaVinculados))
                    LineaSuma("Seleccionados", Formato.euros(seleccionados))
                    LineaSuma("Suma", Formato.euros(total), negrita = true)
                    LineaSuma("Total de la factura", Formato.euros(totalFactura))
                }
                if (totalFactura != null && (selector.marcados.isNotEmpty() || yaVinculados.signum() > 0)) {
                    AvisoCuadre(total, totalFactura)
                }

                selector.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
                Button(
                    onClick = onVincular,
                    enabled = selector.marcados.isNotEmpty() && !selector.enviando,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    if (selector.enviando) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                    else Text(
                        when (selector.marcados.size) {
                            0 -> "Marca los albaranes que quieres vincular"
                            1 -> "Vincular 1 albarán"
                            else -> "Vincular ${selector.marcados.size} albaranes"
                        }
                    )
                }
                OutlinedButton(onClick = onCerrar, enabled = !selector.enviando, shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()) { Text("Cancelar") }
            }
        }
    }
}

/** Un albarán con su casilla: número, fecha y total. Toda la fila se puede tocar. */
@Composable
private fun FilaAlbaran(a: DocumentoResumenDto, marcado: Boolean, onMarcar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onMarcar).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = marcado, onCheckedChange = { onMarcar() })
        Column(Modifier.weight(1f)) {
            Text(a.numero ?: "Sin número", style = MaterialTheme.typography.bodyLarge)
            Text(Formato.fecha(a.fechaEmision), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(Formato.euros(a.total), fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun LineaSuma(etiqueta: String, valor: String, negrita: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(etiqueta, style = MaterialTheme.typography.bodyMedium, fontWeight = if (negrita) FontWeight.Bold else null)
        Text(valor, style = MaterialTheme.typography.bodyMedium, fontWeight = if (negrita) FontWeight.Bold else null)
    }
}

/**
 * Verde si la suma de los albaranes es igual al total de la factura; naranja
 * con la diferencia si no. Se usa en el selector y en el detalle de la factura.
 */
@Composable
fun AvisoCuadre(suma: BigDecimal, totalFactura: BigDecimal) {
    val diferencia = suma.subtract(totalFactura)
    val (texto, fondo, color) = when {
        diferencia.signum() == 0 -> Triple("✓ Los albaranes suman ${Formato.euros(suma)}: cuadra con la factura", PagadoFondo, PagadoTexto)
        diferencia.signum() > 0 -> Triple("⚠ Diferencia: ${Formato.euros(diferencia)} más que la factura", PendienteFondo, PendienteTexto)
        else -> Triple("⚠ Diferencia: faltan ${Formato.euros(diferencia.abs())} para llegar al total de la factura", PendienteFondo, PendienteTexto)
    }
    Text(
        texto, style = MaterialTheme.typography.bodyMedium, color = color,
        modifier = Modifier.fillMaxWidth().background(fondo, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp)
    )
}

/** Suma de los totales de una lista de documentos (los que no tienen total cuentan 0). */
fun suma(documentos: List<DocumentoResumenDto>): BigDecimal =
    documentos.mapNotNull { it.total }.fold(BigDecimal.ZERO, BigDecimal::add)
