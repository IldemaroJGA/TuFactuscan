package com.tufactuscan.app.util

import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Funciones para mostrar importes y fechas en formato español.
 *
 * Uso: Formato.euros(BigDecimal("774.40")) -> "774,40 €";
 *      Formato.fecha("2026-11-02") -> "02/11/2026".
 */
object Formato {

    private val espanol = Locale.forLanguageTag("es-ES")
    private val moneda = NumberFormat.getCurrencyInstance(espanol)
    private val fechaCorta = DateTimeFormatter.ofPattern("dd/MM/yyyy", espanol)

    /** Importe con separadores españoles y símbolo €; "—" si no hay importe. */
    fun euros(importe: BigDecimal?): String = importe?.let { moneda.format(it) } ?: "—"

    /** Convierte una fecha ISO del backend (aaaa-mm-dd) a dd/mm/aaaa. */
    fun fecha(iso: String?): String =
        iso?.let { runCatching { LocalDate.parse(it.take(10)).format(fechaCorta) }.getOrNull() } ?: "Sin fecha"
}
