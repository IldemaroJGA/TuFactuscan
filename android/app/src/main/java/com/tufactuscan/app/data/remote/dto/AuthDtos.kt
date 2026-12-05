package com.tufactuscan.app.data.remote.dto

/**
 * Objetos que viajan entre la app y el backend en el inicio de sesión.
 *
 * Uso: Retrofit + Gson los convierten automáticamente a/desde JSON. Los
 * nombres de los campos coinciden exactamente con los del backend
 * (LoginRequest, LoginResponse y UsuarioResponse en Java).
 */

/** Cuerpo de POST /api/auth/login. */
data class LoginRequestDto(
    val email: String,
    val password: String
)

/** Respuesta de un login correcto: el token y los datos del usuario. */
data class LoginResponseDto(
    val token: String,
    val tipo: String,
    val expiraEn: String,
    val usuario: UsuarioDto
)

/** Datos del usuario autenticado (GET /api/auth/me). */
data class UsuarioDto(
    val id: Long,
    val nombre: String,
    val email: String,
    val rol: String,          // "ADMIN" o "EMPLEADO"
    val activo: Boolean,
    val empresaId: Long,
    val empresaNombre: String
)

/** Formato común de error de la API ({status, error, mensaje, campos}). */
data class ApiErrorDto(
    val status: Int,
    val error: String,
    val mensaje: String,
    val campos: Map<String, String>?
)
