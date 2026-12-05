package com.tufactuscan.app.data.remote

import com.google.gson.Gson
import com.tufactuscan.app.data.remote.dto.ApiErrorDto
import retrofit2.HttpException
import java.io.IOException

/**
 * Traduce cualquier error de red o de la API a un mensaje para el usuario.
 *
 * Uso: en los repositorios, dentro de un catch: mensajeDeError(e).
 * - Sin conexión o servidor apagado -> mensaje de conexión.
 * - Error HTTP -> el "mensaje" que envía el backend en su formato común.
 */
fun mensajeDeError(e: Throwable): String = when (e) {
    is HttpException -> {
        val cuerpo = e.response()?.errorBody()?.string()
        val api = runCatching { Gson().fromJson(cuerpo, ApiErrorDto::class.java) }.getOrNull()
        api?.mensaje ?: "Error del servidor (${e.code()})"
    }
    is IOException -> "No se puede conectar con el servidor. Comprueba la conexión."
    else -> "Se ha producido un error inesperado"
}

/** Indica si el error significa que la sesión ya no es válida (token caducado o rechazado). */
fun esSesionCaducada(e: Throwable): Boolean = e is HttpException && e.code() == 401
