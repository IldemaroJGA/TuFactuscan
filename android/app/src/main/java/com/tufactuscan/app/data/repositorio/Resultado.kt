package com.tufactuscan.app.data.repositorio

/**
 * Resultado de una operación que puede fallar.
 *
 * Uso: los repositorios devuelven Resultado.Ok(dato) o Resultado.Error(mensaje)
 * en lugar de lanzar excepciones, así los ViewModels solo tienen que
 * comprobar con un "when" qué ha pasado y mostrarlo.
 */
sealed interface Resultado<out T> {
    data class Ok<T>(val dato: T) : Resultado<T>
    data class Error(val mensaje: String, val sesionCaducada: Boolean = false) : Resultado<Nothing>
}
