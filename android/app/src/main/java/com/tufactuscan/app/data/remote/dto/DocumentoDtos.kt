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
    val actualizadoEn: String?,
    // Solo en la copia local (el servidor no los envía): estado de envío y motivo si falló
    val estadoSync: String? = null,
    val mensajeSync: String? = null
)

/**
 * Documento completo (DocumentoDetalle en el backend).
 *
 * Uso: lo devuelve GET /api/documentos/{id} y lo muestra la pantalla de
 * detalle. Las listas pueden llegar a null si Gson no las encuentra en el
 * JSON, por eso se leen siempre con .orEmpty().
 */
data class DocumentoDetalleDto(
    val id: Long,
    val uuid: String,
    val tipo: String,
    val numero: String?,
    val fechaEmision: String?,
    val baseImponible: BigDecimal?,
    val cuotaIva: BigDecimal?,
    val total: BigDecimal?,
    val estado: String,
    val proveedorId: Long?,
    val proveedorNombre: String?,
    val proveedorNif: String?,
    val facturaId: Long?,
    val facturaNumero: String?,
    val textoOcr: String?,
    val observaciones: String?,
    val usuarioId: Long?,
    val usuarioNombre: String?,
    val creadoEn: String?,
    val actualizadoEn: String?,
    val lineas: List<LineaDto>?,
    val ficheros: List<FicheroDto>?,
    val albaranes: List<DocumentoResumenDto>?,
    // Solo en la copia local (el servidor no los envía): estado de envío y motivo si falló
    val estadoSync: String? = null,
    val mensajeSync: String? = null
)

/** Línea de detalle de un documento (concepto, cantidad, precio, IVA e importe). */
data class LineaDto(
    val id: Long?,
    val orden: Int,
    val descripcion: String?,
    val cantidad: BigDecimal?,
    val precioUnitario: BigDecimal?,
    val ivaPorcentaje: BigDecimal?,
    val importe: BigDecimal?
)

/** Datos de una imagen o PDF adjunto (el contenido se descargará en el bloque A4). */
data class FicheroDto(
    val id: Long,
    val pagina: Int,
    val tipoMime: String?,
    val tamanoBytes: Long,
    val pdf: Boolean,
    // Solo en la copia local: dónde está guardado en el dispositivo (null si solo está en el servidor)
    val rutaLocal: String? = null
)

/** Cuerpo de PATCH /api/documentos/{id}/estado. Ejemplo: EstadoRequestDto("PAGADO"). */
data class EstadoRequestDto(val estado: String)

/** Cuerpo de PUT /api/documentos/{facturaId}/albaranes: ids del servidor de los albaranes que se añaden. */
data class VincularRequestDto(val albaranIds: List<Long>)

/**
 * Respuesta de vincular o quitar albaranes (VinculacionResponse en el backend).
 * [cuadra] indica si la suma de los albaranes coincide con el total de la factura;
 * [diferencia] es suma - total (positiva si los albaranes suman más).
 */
data class VinculacionDto(
    val facturaId: Long,
    val totalFactura: BigDecimal?,
    val sumaAlbaranes: BigDecimal?,
    val diferencia: BigDecimal?,
    val cuadra: Boolean,
    val albaranes: List<DocumentoResumenDto>?
)
