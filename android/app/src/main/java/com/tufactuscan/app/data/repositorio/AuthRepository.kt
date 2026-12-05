package com.tufactuscan.app.data.repositorio

import com.tufactuscan.app.data.remote.TuFactuScanApi
import com.tufactuscan.app.data.remote.dto.LoginRequestDto
import com.tufactuscan.app.data.remote.mensajeDeError
import com.tufactuscan.app.data.sesion.Sesion
import com.tufactuscan.app.data.sesion.SesionRepository

/**
 * Inicio y cierre de sesión.
 *
 * Uso: lo llama LoginViewModel. Si el login es correcto, guarda la sesión;
 * a partir de ese momento el interceptor añade el token a cada petición.
 */
class AuthRepository(
    private val api: TuFactuScanApi,
    private val sesiones: SesionRepository
) {

    /** Comprueba las credenciales en el servidor y guarda la sesión si son correctas. */
    suspend fun iniciarSesion(email: String, password: String): Resultado<Sesion> = try {
        val respuesta = api.login(LoginRequestDto(email.trim(), password))
        val sesion = Sesion(
            token = respuesta.token,
            nombre = respuesta.usuario.nombre,
            email = respuesta.usuario.email,
            rol = respuesta.usuario.rol,
            empresaNombre = respuesta.usuario.empresaNombre
        )
        sesiones.guardar(sesion)
        Resultado.Ok(sesion)
    } catch (e: Exception) {
        Resultado.Error(mensajeDeError(e))
    }

    /** Cierra la sesión en este dispositivo. */
    suspend fun cerrarSesion() = sesiones.cerrar()
}
