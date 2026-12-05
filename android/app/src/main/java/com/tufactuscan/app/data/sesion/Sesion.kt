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
    val empresaNombre: String
) {
    /** Indica si el usuario es administrador de su empresa. */
    val esAdmin: Boolean get() = rol == "ADMIN"
}
