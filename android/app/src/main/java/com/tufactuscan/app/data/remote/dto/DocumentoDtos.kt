package com.tufactuscan.app.data.remote.dto

import java.math.BigDecimal

/**
 * Objetos de documentos tal como los devuelve el backend.
 *
 * Uso: los importes se reciben como BigDecimal (nunca Double, para no
 * perder céntimos) y las fechas como texto ISO ("2026-11-02"), que se
 * convierten a LocalDate al mostrarlas.
 */

/** Respuesta paginada común de la API (PaginaResponse en el backend). */
data class PaginaDto<T>(
    val contenido: List<T>,
    val pagina: Int,
    val tamano: Int,
    val totalElementos: Long,
    val totalPaginas: Int
)

/** Documento en los listados (DocumentoResumen en el backend). */
data class DocumentoResumenDto(
    val id: Long,
    val uuid: String,
    val tipo: String,              // "FACTURA" o "ALBARAN"
    val numero: String?,
    val fechaEmision: String?,
    val total: BigDecimal?,
    val estado: String,            // "PENDIENTE", "REVISADO" o "PAGADO"
    val proveedorId: Long?,
    val proveedorNombre: String?,
    val facturaId: Long?,
    val facturaNumero: String?,
    val numAlbaranes: Int,
    val actualizadoEn: String?
)
