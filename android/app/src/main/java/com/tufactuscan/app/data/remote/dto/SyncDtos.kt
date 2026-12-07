package com.tufactuscan.app.data.remote.dto

import java.math.BigDecimal

// ---------------------------------------------------------------- descarga (GET /api/sync/cambios)

/**
 * Respuesta de GET /api/sync/cambios (CambiosResponse en el backend).
 *
 * Uso: DocumentoRepository la aplica sobre la copia local.
 * - [servidorAhora]: hora del servidor; se guarda y se envía como "desde" la próxima vez.
 * - [documentos]: documentos creados o cambiados (completos, con líneas y ficheros).
 * - [eliminados]: uuid de los documentos borrados, para quitarlos del móvil.
 * - [proveedores]: lista completa de proveedores de la empresa.
 */
data class CambiosResponseDto(
    val servidorAhora: String,
    val documentos: List<DocumentoDetalleDto>?,
    val eliminados: List<String>?,
    val proveedores: List<ProveedorDto>?
)

// ---------------------------------------------------------------- subida (POST /api/sync/subir)

/** Línea de un documento al enviarlo (LineaRequest en el backend). */
data class LineaRequestDto(
    val descripcion: String?,
    val cantidad: BigDecimal?,
    val precioUnitario: BigDecimal?,
    val ivaPorcentaje: BigDecimal?,
    val importe: BigDecimal?
)

/** Datos de un documento al enviarlo (DocumentoRequest en el backend). */
data class DocumentoRequestDto(
    val uuid: String,
    val tipo: String,
    val proveedorId: Long?,
    val numero: String?,
    val fechaEmision: String?,          // ISO: 2026-11-28
    val baseImponible: BigDecimal?,
    val cuotaIva: BigDecimal?,
    val total: BigDecimal?,
    val textoOcr: String?,
    val observaciones: String?,
    val lineas: List<LineaRequestDto>
)

/**
 * Un documento del lote de sincronización (DocumentoSync en el backend).
 * [modificadoEn] (ISO en UTC) decide quién gana si el servidor también lo ha cambiado.
 * [proveedorNif] y [proveedorNombre] sirven para dar de alta un proveedor nuevo.
 */
data class DocumentoSyncDto(
    val documento: DocumentoRequestDto,
    val modificadoEn: String,
    val eliminado: Boolean,
    val proveedorNif: String?,
    val proveedorNombre: String?
)

/** Cuerpo de POST /api/sync/subir: como máximo 100 documentos. */
data class SubidaSyncRequestDto(val documentos: List<DocumentoSyncDto>)

/**
 * Resultado de un documento enviado.
 * [resultado]: CREADO, ACTUALIZADO, ELIMINADO, DESCARTADO (el servidor tenía
 * una versión más reciente) o RECHAZADO (el motivo va en [mensaje]).
 */
data class ResultadoSyncDto(
    val uuid: String,
    val id: Long?,
    val resultado: String,
    val mensaje: String?,
    val actualizadoEn: String?
)

/** Respuesta de POST /api/sync/subir. */
data class SubidaSyncResponseDto(
    val aceptados: Int,
    val rechazados: Int,
    val resultados: List<ResultadoSyncDto>?
)
