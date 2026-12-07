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
    val empresaNombre: String,
    // Datos de la empresa como cliente de las facturas (la app los compara con cada factura escaneada)
    val empresaNif: String?,
    val empresaCodigoPostal: String?,
    val empresaMunicipio: String?,
    val empresaFormaJuridica: String?,   // AUTONOMO, SL o SA
    val cargo: String?
)

/**
 * Cuerpo de POST /api/auth/registro (RegistroRequest en el backend).
 * Los nombres de los campos son los del JSON: si el servidor rechaza uno,
 * lo indica con ese mismo nombre en "campos" (p. ej. "nif").
 */
data class RegistroRequestDto(
    val formaJuridica: String,        // AUTONOMO, SL o SA
    val cargo: String,                // p. ej. ADMINISTRADOR_UNICO
    val nombre: String,
    val apellidos: String,
    val email: String,
    val password: String,
    val passwordConfirmacion: String,
    val razonSocial: String,
    val nombreComercial: String?,
    val nif: String,
    val emailEmpresa: String,
    val direccion: String,
    val codigoPostal: String,
    val municipio: String,
    val provincia: String,
    val telefono: String,
    val aceptaPrivacidad: Boolean
)

/** Formato común de error de la API ({status, error, mensaje, campos}). */
data class ApiErrorDto(
    val status: Int,
    val error: String,
    val mensaje: String,
    val campos: Map<String, String>?
)
