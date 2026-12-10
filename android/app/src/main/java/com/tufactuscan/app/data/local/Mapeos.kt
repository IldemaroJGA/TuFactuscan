package com.tufactuscan.app.data.local

import com.tufactuscan.app.data.remote.dto.DocumentoDetalleDto
import com.tufactuscan.app.data.remote.dto.DocumentoResumenDto
import com.tufactuscan.app.data.remote.dto.FicheroDto
import com.tufactuscan.app.data.remote.dto.LineaDto
import com.tufactuscan.app.data.remote.dto.ProveedorDto
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Conversiones entre las tablas locales y los objetos que usan las pantallas.
 *
 * Uso: las pantallas siguen trabajando con DocumentoResumenDto y
 * DocumentoDetalleDto (los mismos que llegan del servidor), así no hay que
 * cambiarlas para leer de la base de datos local. Un documento que aún no
 * está en el servidor lleva id = [SIN_ID].
 */

/** id que se muestra para un documento que todavía no se ha enviado al servidor. */
const val SIN_ID = -1L

/** Fila de la tabla -> elemento del listado. */
fun DocumentoConAlbaranes.aResumen(): DocumentoResumenDto = with(documento) {
    DocumentoResumenDto(
        id = idServidor ?: SIN_ID, uuid = uuid, tipo = tipo, numero = numero, fechaEmision = fechaEmision,
        total = total, estado = estado, proveedorId = proveedorId, proveedorNombre = proveedorNombre,
        facturaId = facturaId, facturaNumero = facturaNumero, numAlbaranes = numAlbaranes,
        actualizadoEn = actualizadoEn, estadoSync = estadoSync, mensajeSync = mensajeSync
    )
}

/** Albarán vinculado (sin contar sus propios albaranes, que no tiene). */
fun DocumentoEntity.aResumen(): DocumentoResumenDto = DocumentoConAlbaranes(this, 0).aResumen()

/** Documento completo + sus albaranes -> objeto del detalle. */
fun DocumentoCompleto.aDetalle(albaranes: List<DocumentoEntity>): DocumentoDetalleDto = with(documento) {
    DocumentoDetalleDto(
        id = idServidor ?: SIN_ID, uuid = uuid, tipo = tipo, numero = numero, fechaEmision = fechaEmision,
        baseImponible = baseImponible, cuotaIva = cuotaIva, total = total, estado = estado,
        proveedorId = proveedorId, proveedorNombre = proveedorNombre, proveedorNif = proveedorNif,
        facturaId = facturaId, facturaNumero = facturaNumero, textoOcr = textoOcr, observaciones = observaciones,
        usuarioId = usuarioId, usuarioNombre = usuarioNombre, creadoEn = creadoEn, actualizadoEn = actualizadoEn,
        lineas = lineas.sortedBy { it.orden }.map {
            LineaDto(it.idServidor, it.orden, it.descripcion, it.cantidad, it.precioUnitario, it.ivaPorcentaje, it.importe)
        },
        ficheros = ficheros.sortedBy { it.pagina }.map {
            FicheroDto(it.idServidor ?: SIN_ID, it.pagina, it.tipoMime, it.tamanoBytes, it.pdf, it.rutaLocal)
        },
        albaranes = albaranes.map { it.aResumen() },
        estadoSync = estadoSync, mensajeSync = mensajeSync
    )
}

/**
 * Documento que llega del servidor -> fila de la tabla (ya sincronizada).
 * [modificadoEn] se toma de su fecha de actualización en el servidor.
 */
fun DocumentoDetalleDto.aEntidad(): DocumentoEntity = DocumentoEntity(
    uuid = uuid, idServidor = id, tipo = tipo, numero = numero, fechaEmision = fechaEmision,
    baseImponible = baseImponible, cuotaIva = cuotaIva, total = total, estado = estado,
    proveedorId = proveedorId, proveedorNombre = proveedorNombre, proveedorNif = proveedorNif,
    facturaId = facturaId, facturaNumero = facturaNumero, textoOcr = textoOcr, observaciones = observaciones,
    usuarioId = usuarioId, usuarioNombre = usuarioNombre, creadoEn = creadoEn, actualizadoEn = actualizadoEn,
    modificadoEn = milisDe(actualizadoEn), eliminado = false,
    estadoSync = EstadoSync.SINCRONIZADO, mensajeSync = null
)

/** Líneas que llegan del servidor -> filas de la tabla. */
fun DocumentoDetalleDto.lineasEntidad(): List<LineaEntity> = lineas.orEmpty().map {
    LineaEntity(
        documentoUuid = uuid, idServidor = it.id, orden = it.orden, descripcion = it.descripcion,
        cantidad = it.cantidad, precioUnitario = it.precioUnitario, ivaPorcentaje = it.ivaPorcentaje, importe = it.importe
    )
}

/**
 * Ficheros que llegan del servidor -> filas de la tabla. Si el móvil ya
 * tenía una copia de esa página (porque se escaneó aquí), se conserva su
 * ruta local para poder verla sin conexión.
 */
fun DocumentoDetalleDto.ficherosEntidad(locales: List<FicheroEntity>): List<FicheroEntity> = ficheros.orEmpty().map { f ->
    val local = locales.firstOrNull { it.idServidor == f.id } ?: locales.firstOrNull { it.pagina == f.pagina && it.pdf == f.pdf }
    FicheroEntity(
        idLocal = local?.idLocal ?: 0, documentoUuid = uuid, idServidor = f.id, pagina = f.pagina,
        tipoMime = f.tipoMime, tamanoBytes = f.tamanoBytes, pdf = f.pdf, rutaLocal = local?.rutaLocal, subido = true
    )
}

/** Proveedor del servidor -> fila de la tabla, y al revés. */
fun ProveedorDto.aEntidad() = ProveedorEntity(id, nombre, nif, email, telefono, direccion)
fun ProveedorEntity.aDto() = ProveedorDto(id, nombre, nif, email, telefono, direccion)

/**
 * Fecha y hora del servidor ("2026-12-07T10:15:02", hora de España) ->
 * milisegundos UTC. Si no se puede leer, devuelve 0 (lo más antiguo posible).
 */
private fun milisDe(fechaHora: String?): Long {
    if (fechaHora == null) return 0L
    return runCatching { LocalDateTime.parse(fechaHora.take(19)).atZone(ZONA_ESPANA).toInstant().toEpochMilli() }
        .recoverCatching { Instant.parse(fechaHora).toEpochMilli() }
        .getOrDefault(0L)
}

private val ZONA_ESPANA: ZoneId = ZoneId.of("Europe/Madrid")
