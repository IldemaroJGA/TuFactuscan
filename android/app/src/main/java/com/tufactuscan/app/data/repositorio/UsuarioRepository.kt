package com.tufactuscan.app.data.repositorio

import com.tufactuscan.app.data.remote.TuFactuScanApi
import com.tufactuscan.app.data.remote.dto.CambioPasswordDto
import com.tufactuscan.app.data.remote.dto.UsuarioAdminDto
import com.tufactuscan.app.data.remote.dto.UsuarioCrearDto
import com.tufactuscan.app.data.remote.dto.UsuarioEditarDto
import com.tufactuscan.app.data.remote.errorDeApi
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/**
 * Resultado de una acción de administración (crear, editar, borrar...).
 *
 * Uso: Ok con el dato, o Error con el mensaje general y, si el servidor los
 * indica, los errores de cada campo (clave = nombre del campo del JSON, p. ej.
 * "telefono") para marcarlos en rojo. [Error.sesionCaducada] indica que hay
 * que volver al login.
 */
sealed interface ResultadoAccion<out T> {
    data class Ok<T>(val dato: T) : ResultadoAccion<T>
    data class Error(
        val mensaje: String,
        val campos: Map<String, String> = emptyMap(),
        val sesionCaducada: Boolean = false
    ) : ResultadoAccion<Nothing>
}

/** Mensaje cuando no hay red: las pantallas de administración necesitan conexión para hacer cambios. */
const val SIN_CONEXION = "Necesitas conexión para hacer cambios. Comprueba la red e inténtalo de nuevo."

/**
 * Ejecuta una llamada a la API y traduce cualquier error a [ResultadoAccion.Error].
 * Uso en los repositorios: accion { api.crearUsuario(datos) }.
 */
internal suspend fun <T> accion(llamada: suspend () -> T): ResultadoAccion<T> = try {
    ResultadoAccion.Ok(llamada())
} catch (e: HttpException) {
    val error = errorDeApi(e)
    ResultadoAccion.Error(
        error?.mensaje ?: "Error del servidor (${e.code()})",
        error?.campos.orEmpty(),
        sesionCaducada = e.code() == 401
    )
} catch (e: IOException) {
    ResultadoAccion.Error(SIN_CONEXION)
} catch (e: Exception) {
    ResultadoAccion.Error("Se ha producido un error inesperado")
}

/** Para las respuestas sin cuerpo (204): si no es correcta, lanza el error para que [accion] lo traduzca. */
internal fun Response<Unit>.comprobar() {
    if (!isSuccessful) throw HttpException(this)
}

/**
 * Gestión de los usuarios de la empresa (solo administrador) y cambio de la
 * contraseña propia (cualquier usuario).
 *
 * Uso: lo llaman UsuariosViewModel y CambiarPasswordViewModel. Trabaja
 * siempre contra el servidor (necesita conexión): los usuarios no se guardan
 * en el móvil. Las reglas las aplica el backend: un administrador no puede
 * quitarse su rol ni desactivarse, y el correo no se cambia.
 */
class UsuarioRepository(private val api: TuFactuScanApi) {

    suspend fun listar(): ResultadoAccion<List<UsuarioAdminDto>> = accion { api.usuarios() }

    suspend fun crear(datos: UsuarioCrearDto): ResultadoAccion<UsuarioAdminDto> = accion { api.crearUsuario(datos) }

    suspend fun editar(id: Long, datos: UsuarioEditarDto): ResultadoAccion<UsuarioAdminDto> =
        accion { api.editarUsuario(id, datos) }

    /** Desactiva al usuario: deja de poder entrar al momento (no se borra). */
    suspend fun desactivar(id: Long): ResultadoAccion<Unit> = accion { api.desactivarUsuario(id).comprobar() }

    suspend fun cambiarPassword(actual: String, nueva: String): ResultadoAccion<Unit> =
        accion { api.cambiarPassword(CambioPasswordDto(actual, nueva)).comprobar() }
}
