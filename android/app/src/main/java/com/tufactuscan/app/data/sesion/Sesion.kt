package com.tufactuscan.app.data.sesion

/**
 * Datos de la sesión iniciada que la app necesita recordar.
 *
 * Uso: lo guarda y lo publica [SesionRepository]. Si es null, no hay
 * sesión y se muestra la pantalla de inicio de sesión.
 */
data class Sesion(
    val token: String,
    val nombre: String,
    val email: String,
    val rol: String,
    val empresaNombre: String,
    // Datos de la empresa como cliente de las facturas ("" si la sesión es anterior a este cambio)
    val empresaNif: String = "",
    val empresaCodigoPostal: String = "",
    val empresaMunicipio: String = "",
    // Historial del domicilio fiscal: cada factura se comprueba con el vigente en su fecha
    val historialFiscal: List<VersionFiscal> = emptyList()
) {
    /** Indica si el usuario es administrador de su empresa. */
    val esAdmin: Boolean get() = rol == "ADMIN"
}

/**
 * Domicilio fiscal de la empresa desde una fecha (una versión del historial).
 *
 * Uso: la revisión de un documento elige la versión vigente en la fecha de la
 * factura, así un cambio de domicilio no hace saltar avisos en las facturas
 * anteriores al cambio. [validoDesde] es una fecha ISO (2027-01-01).
 */
data class VersionFiscal(
    val validoDesde: String,
    val codigoPostal: String,
    val municipio: String
)
