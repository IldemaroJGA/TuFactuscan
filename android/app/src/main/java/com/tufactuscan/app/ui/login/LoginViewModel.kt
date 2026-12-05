package com.tufactuscan.app.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tufactuscan.app.data.repositorio.AuthRepository
import com.tufactuscan.app.data.repositorio.Resultado
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Todo lo que la pantalla de login necesita para dibujarse. */
data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val cargando: Boolean = false,
    val error: String? = null
) {
    /** El botón solo se activa con los dos campos rellenos y sin una petición en curso. */
    val puedeEnviar: Boolean get() = email.isNotBlank() && password.isNotBlank() && !cargando
}

/**
 * Lógica de la pantalla de inicio de sesión (patrón MVVM).
 *
 * Uso: la pantalla llama a los métodos al escribir o pulsar el botón y
 * dibuja el [estado]. Si el login es correcto no hace falta navegar: el
 * repositorio guarda la sesión y MainActivity cambia de pantalla solo.
 */
class LoginViewModel(private val auth: AuthRepository) : ViewModel() {

    private val _estado = MutableStateFlow(LoginUiState())
    val estado: StateFlow<LoginUiState> = _estado.asStateFlow()

    fun cambiarEmail(valor: String) = _estado.update { it.copy(email = valor, error = null) }

    fun cambiarPassword(valor: String) = _estado.update { it.copy(password = valor, error = null) }

    /** Envía las credenciales al servidor en segundo plano. */
    fun iniciarSesion() {
        val actual = _estado.value
        if (!actual.puedeEnviar) return
        _estado.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            when (val r = auth.iniciarSesion(actual.email, actual.password)) {
                is Resultado.Ok -> _estado.update { it.copy(cargando = false) }
                is Resultado.Error -> _estado.update { it.copy(cargando = false, error = r.mensaje) }
            }
        }
    }
}
