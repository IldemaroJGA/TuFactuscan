package com.tufactuscan.app.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tufactuscan.app.data.repositorio.AuthRepository
import com.tufactuscan.app.data.repositorio.ResultadoAccion
import com.tufactuscan.app.data.repositorio.UsuarioRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Estado del formulario «Cambiar contraseña». */
data class CambiarPasswordUiState(
    val actual: String = "",
    val nueva: String = "",
    val repetida: String = "",
    val errores: Map<String, String> = emptyMap(),   // "passwordActual", "passwordNueva", "repetida"
    val errorGeneral: String? = null,
    val enviando: Boolean = false,
    val hecho: Boolean = false                        // cambiada: se muestra el aviso y se vacía el formulario
)

/**
 * Lógica de «Cambiar contraseña» (cualquier usuario, patrón MVVM).
 *
 * Uso: pide la contraseña actual (para que nadie pueda cambiarla con una
 * sesión ajena abierta), la nueva y repetirla. Mismas reglas que el registro:
 * mínimo 8 caracteres con una letra y un número. Necesita conexión.
 */
class CambiarPasswordViewModel(
    private val repo: UsuarioRepository,
    private val auth: AuthRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(CambiarPasswordUiState())
    val estado: StateFlow<CambiarPasswordUiState> = _estado.asStateFlow()

    /** Vacía el formulario (al abrir la pantalla). */
    fun reiniciar() {
        if (!_estado.value.enviando) _estado.value = CambiarPasswordUiState()
    }

    fun cambiarActual(v: String) = _estado.update { it.copy(actual = v, errores = it.errores - "passwordActual", errorGeneral = null, hecho = false) }
    fun cambiarNueva(v: String) = _estado.update { it.copy(nueva = v, errores = it.errores - "passwordNueva", errorGeneral = null, hecho = false) }
    fun cambiarRepetida(v: String) = _estado.update { it.copy(repetida = v, errores = it.errores - "repetida", errorGeneral = null, hecho = false) }

    fun guardar() {
        val e = _estado.value
        if (e.enviando) return
        val errores = buildMap {
            if (e.actual.isBlank()) put("passwordActual", "Escribe tu contraseña actual")
            when {
                e.nueva.length < 8 -> put("passwordNueva", "Mínimo 8 caracteres")
                !e.nueva.any { it.isLetter() } || !e.nueva.any { it.isDigit() } -> put("passwordNueva", "Debe tener al menos una letra y un número")
                e.nueva == e.actual -> put("passwordNueva", "La nueva contraseña debe ser distinta de la actual")
            }
            if (e.repetida != e.nueva) put("repetida", "Las contraseñas no coinciden")
        }
        if (errores.isNotEmpty()) {
            _estado.update { it.copy(errores = errores) }
            return
        }
        _estado.update { it.copy(enviando = true, errorGeneral = null) }
        viewModelScope.launch {
            when (val r = repo.cambiarPassword(e.actual, e.nueva)) {
                is ResultadoAccion.Ok -> _estado.value = CambiarPasswordUiState(hecho = true)
                is ResultadoAccion.Error -> {
                    if (r.sesionCaducada) auth.sesionCaducada()
                    // El backend responde 409 si la contraseña actual no es correcta
                    val errores409 = if (r.mensaje.contains("actual", ignoreCase = true)) mapOf("passwordActual" to r.mensaje) else emptyMap()
                    val campos = r.campos + errores409
                    _estado.update { it.copy(enviando = false, errores = campos, errorGeneral = r.mensaje.takeIf { campos.isEmpty() }) }
                }
            }
        }
    }
}
