package com.tufactuscan.app.data.remote.dto

/**
 * Objetos de las pantallas de administración (usuarios, proveedores, datos de
 * la empresa y contraseña).
 *
 * Uso: Retrofit + Gson los convierten a/desde JSON. Los nombres de los campos
 * coinciden con los del backend; si el servidor rechaza uno, lo indica con ese
 * mismo nombre en "campos" (p. ej. "telefono"), y la pantalla lo marca en rojo.
 */

// ---------------------------------------------------------------- usuarios (/api/usuarios)

/** Usuario de la empresa tal como lo lista el backend (UsuarioResponse). */
data class UsuarioAdminDto(
    val id: Long,
    val nombre: String,
    val apellidos: String?,
    val email: String,
    val rol: String,              // "ADMIN" o "EMPLEADO"
    val activo: Boolean,
    val ultimoAcceso: String?
) {
    /** "Laura Martín" (nombre y apellidos). */
    val nombreCompleto: String get() = listOfNotNull(nombre, apellidos?.takeIf { it.isNotBlank() }).joinToString(" ")
}

/** Cuerpo de POST /api/usuarios: alta de un empleado con su contraseña inicial. */
data class UsuarioCrearDto(
    val nombre: String,
    val apellidos: String?,
    val email: String,
    val password: String,
    val rol: String
)

/** Cuerpo de PUT /api/usuarios/{id}. El correo no se cambia: es con el que inicia sesión. */
data class UsuarioEditarDto(
    val nombre: String,
    val apellidos: String?,
    val rol: String,
    val activo: Boolean
)

/** Cuerpo de PUT /api/usuarios/me/password. */
data class CambioPasswordDto(
    val passwordActual: String,
    val passwordNueva: String
)

// ---------------------------------------------------------------- proveedores (/api/proveedores)

/** Cuerpo de POST y PUT /api/proveedores. Solo el nombre es obligatorio. */
data class ProveedorRequestDto(
    val nombre: String,
    val nif: String?,
    val email: String?,
    val telefono: String?,
    val direccion: String?
)

// ---------------------------------------------------------------- empresa (/api/empresa)

/**
 * Una versión de los datos fiscales de la empresa (historial).
 * [validoDesde] es una fecha ISO (2027-01-01): las facturas con esa fecha o
 * posterior se comprueban con estos datos. [usuario] es quien hizo el cambio.
 */
data class DatosFiscalesDto(
    val id: Long,
    val razonSocial: String,
    val formaJuridica: String?,
    val direccion: String?,
    val codigoPostal: String?,
    val municipio: String?,
    val provincia: String?,
    val validoDesde: String,
    val motivo: String,
    val usuario: String?,
    val creadoEn: String?
)

/** Datos de la empresa (GET /api/empresa): vigentes, contacto e historial (el más reciente primero). */
data class EmpresaDto(
    val id: Long,
    val nif: String,
    val formaJuridica: String?,
    val razonSocial: String,
    val nombreComercial: String?,
    val direccion: String?,
    val codigoPostal: String?,
    val municipio: String?,
    val provincia: String?,
    val email: String?,
    val telefono: String?,
    val creadoEn: String?,
    val historial: List<DatosFiscalesDto>?
)

/** Cuerpo de PUT /api/empresa/contacto (se cambia sin trámite). */
data class ContactoDto(
    val nombreComercial: String?,
    val email: String,
    val telefono: String
)

/** Cuerpo de POST /api/empresa/datos-fiscales (trámite protegido). */
data class CambioFiscalDto(
    val razonSocial: String,
    val formaJuridica: String,
    val direccion: String,
    val codigoPostal: String,
    val municipio: String,
    val provincia: String,
    val validoDesde: String,          // ISO: 2027-01-01
    val motivo: String,
    val password: String,
    val confirmaDocumentacion: Boolean
)
