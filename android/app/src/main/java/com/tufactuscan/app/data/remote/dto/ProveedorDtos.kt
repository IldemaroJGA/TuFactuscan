package com.tufactuscan.app.data.remote.dto

/**
 * Proveedor tal como lo devuelve el backend (ProveedorResponse).
 *
 * Uso: tras el OCR, la app busca el proveedor por el NIF leído para
 * asignarlo al documento sin que el usuario tenga que elegirlo.
 */
data class ProveedorDto(
    val id: Long,
    val nombre: String,
    val nif: String?,
    val email: String?,
    val telefono: String?,
    val direccion: String?
)
