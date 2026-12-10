package com.tufactuscan.app.ui.comun

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Formato con el que se escriben las fechas en los formularios: 02/11/2026. */
private val FORMATO_FECHA: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/**
 * Campo de fecha con calendario.
 *
 * Uso: CampoFecha("Fecha (dd/mm/aaaa)", texto, onCambio = { … }, error = …, maxima = LocalDate.now())
 * - La fecha se puede escribir a mano (dd/mm/aaaa), por ejemplo para corregir
 *   un número de la que ha leído el OCR.
 * - El icono del calendario abre el selector de fecha de Android (Material 3).
 *   Si el campo ya tiene una fecha válida, el calendario se abre en ella.
 * - [minima] y [maxima] limitan las fechas que se pueden elegir en el
 *   calendario (las demás aparecen desactivadas). La validación del formulario
 *   sigue comprobando también lo que se escribe a mano.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CampoFecha(
    etiqueta: String,
    valor: String,
    onCambio: (String) -> Unit,
    error: String?,
    modifier: Modifier = Modifier,
    ayuda: String? = null,
    minima: LocalDate? = null,
    maxima: LocalDate? = null
) {
    var calendarioAbierto by remember { mutableStateOf(false) }
    val textoAbajo = error ?: ayuda   // el error tiene prioridad sobre la ayuda

    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        isError = error != null,
        supportingText = if (textoAbajo != null) { { Text(textoAbajo) } } else null,
        singleLine = true,
        trailingIcon = {
            IconButton(onClick = { calendarioAbierto = true }) {
                Icon(Icons.Filled.DateRange, contentDescription = "Abrir el calendario")
            }
        },
        modifier = modifier
    )

    if (calendarioAbierto) {
        val estado = rememberDatePickerState(
            initialSelectedDateMillis = leer(valor)?.let { aMilis(it) },
            yearRange = (minima?.year ?: 2000)..(maxima?.year ?: (LocalDate.now().year + 1)),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    val dia = deMilis(utcTimeMillis)
                    return (minima == null || !dia.isBefore(minima)) && (maxima == null || !dia.isAfter(maxima))
                }

                override fun isSelectableYear(year: Int): Boolean =
                    (minima == null || year >= minima.year) && (maxima == null || year <= maxima.year)
            }
        )
        DatePickerDialog(
            onDismissRequest = { calendarioAbierto = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        estado.selectedDateMillis?.let { onCambio(deMilis(it).format(FORMATO_FECHA)) }
                        calendarioAbierto = false
                    },
                    enabled = estado.selectedDateMillis != null
                ) { Text("Aceptar") }
            },
            dismissButton = { TextButton(onClick = { calendarioAbierto = false }) { Text("Cancelar") } }
        ) {
            DatePicker(state = estado)
        }
    }
}

/** El calendario trabaja con milisegundos en UTC (medianoche del día). */
private fun aMilis(fecha: LocalDate): Long = fecha.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun deMilis(milis: Long): LocalDate = Instant.ofEpochMilli(milis).atZone(ZoneOffset.UTC).toLocalDate()

/** "02/11/2026" (también 2/11/2026 o 02-11-2026) -> LocalDate, o null si no es una fecha válida. */
private fun leer(texto: String): LocalDate? {
    val partes = texto.trim().split('/', '-', '.')
    if (partes.size != 3) return null
    val numeros = partes.map { it.toIntOrNull() ?: return null }
    val (d, m, a) = numeros
    return runCatching { LocalDate.of(if (a < 100) a + 2000 else a, m, d) }.getOrNull()
}
