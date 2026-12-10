package com.tufactuscan.app.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tufactuscan.app.data.remote.dto.UsuarioAdminDto
import com.tufactuscan.app.data.remote.dto.UsuarioCrearDto
import com.tufactuscan.app.data.remote.dto.UsuarioEditarDto
import com.tufactuscan.app.data.repositorio.AuthRepository
import com.tufactuscan.app.data.repositorio.ResultadoAccion
import com.tufactuscan.app.data.repositorio.UsuarioRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Qué ficha está abierta: alta de un empleado o edición de uno existente. */
sealed interface FichaUsuario {
    data object Nuevo : FichaUsuario
    data class Existente(val usuario: UsuarioAdminDto) : FichaUsuario
}

/** Campos del formulario de usuario. La contraseña y el correo solo se usan en el alta. */
data class FormularioUsuario(
    val nombre: String = "",
    val apellidos: String = "",
    val email: String = "",
    val password: String = "",
    val rol: String = "EMPLEADO"
)

/** Todo lo que la pantalla de usuarios necesita para dibujarse. */
data class UsuariosUiState(
    val usuarios: List<UsuarioAdminDto> = emptyList(),
    val cargando: Boolean = false,
    val error: String? = null,                         // no se ha podido cargar la lista
    val ficha: FichaUsuario? = null,                   // null = ninguna ficha abierta
    val formulario: FormularioUsuario = FormularioUsuario(),
    val errores: Map<String, String> = emptyMap(),     // clave = campo del JSON ("nombre", "email"...)
    val errorGeneral: String? = null,
    val enviando: Boolean = false,
    val confirmarDesactivar: Boolean = false,
    val aviso: String? = null                          // mensaje temporal (snackbar)
)

/**
 * Lógica de la pantalla «Usuarios» (solo administrador, patrón MVVM).
 *
 * Uso: lista los usuarios de la empresa; «Nuevo empleado» abre la ficha de
 * alta (nombre, apellidos, correo, contraseña inicial y rol) y tocar un
 * usuario abre su ficha de edición (nombre, apellidos y rol; el correo no se
 * cambia). Desde la ficha se desactiva (con confirmación) o se reactiva.
 *
 * Regla: el administrador no puede quitarse su propio rol ni desactivarse
 * ([esUnoMismo]), para que la empresa nunca se quede sin administrador. La
 * pantalla bloquea esas opciones y el backend también lo impide.
 * Necesita conexión: los usuarios no se guardan en el móvil.
 */
class UsuariosViewModel(
    private val repo: UsuarioRepository,
    private val auth: AuthRepository,
    /** Correo del usuario de la sesión, para reconocer su propia ficha. */
    private val emailPropio: String
) : ViewModel() {

    private val _estado = MutableStateFlow(UsuariosUiState())
    val estado: StateFlow<UsuariosUiState> = _estado.asStateFlow()

    /** Descarga la lista de usuarios (la pantalla lo llama cada vez que se abre). */
    /** Indica si [usuario] es quien ha iniciado sesión. */
    fun esUnoMismo(usuario: UsuarioAdminDto): Boolean = usuario.email.equals(emailPropio, ignoreCase = true)

    fun cargar() {
        _estado.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            when (val r = repo.listar()) {
                is ResultadoAccion.Ok -> _estado.update { e ->
                    // Si hay una ficha abierta, se refresca con los datos nuevos del usuario
                    val ficha = (e.ficha as? FichaUsuario.Existente)?.let { f ->
                        r.dato.find { it.id == f.usuario.id }?.let { FichaUsuario.Existente(it) }
                    } ?: e.ficha.takeIf { it is FichaUsuario.Nuevo }
                    e.copy(usuarios = r.dato, cargando = false, ficha = ficha)
                }
                is ResultadoAccion.Error -> {
                    if (r.sesionCaducada) auth.sesionCaducada()
                    _estado.update { it.copy(cargando = false, error = r.mensaje) }
                }
            }
        }
    }

    /** Abre la ficha de alta de un empleado. */
    fun nuevo() = _estado.update {
        it.copy(ficha = FichaUsuario.Nuevo, formulario = FormularioUsuario(), errores = emptyMap(), errorGeneral = null)
    }

    /** Abre la ficha de un usuario con sus datos. */
    fun abrir(usuario: UsuarioAdminDto) = _estado.update {
        it.copy(
            ficha = FichaUsuario.Existente(usuario),
            formulario = FormularioUsuario(usuario.nombre, usuario.apellidos.orEmpty(), usuario.email, "", usuario.rol),
            errores = emptyMap(), errorGeneral = null
        )
    }

    fun cerrarFicha() = _estado.update { it.copy(ficha = null, errores = emptyMap(), errorGeneral = null) }

    /** Cambia el formulario y quita el error del campo [campo] mientras se corrige. */
    fun editar(campo: String, cambio: FormularioUsuario.() -> FormularioUsuario) =
        _estado.update { it.copy(formulario = it.formulario.cambio(), errores = it.errores - campo, errorGeneral = null) }

    /** Guarda la ficha: alta o edición según la ficha abierta. */
    fun guardar() {
        val e = _estado.value
        val ficha = e.ficha ?: return
        if (e.enviando) return
        val errores = validar(e.formulario, nuevo = ficha is FichaUsuario.Nuevo)
        if (errores.isNotEmpty()) {
            _estado.update { it.copy(errores = errores) }
            return
        }
        val f = e.formulario
        _estado.update { it.copy(enviando = true, errorGeneral = null) }
        viewModelScope.launch {
            val r = when (ficha) {
                FichaUsuario.Nuevo -> repo.crear(
                    UsuarioCrearDto(f.nombre.trim(), f.apellidos.trim().ifBlank { null }, f.email.trim(), f.password, f.rol)
                )
                is FichaUsuario.Existente -> repo.editar(
                    ficha.usuario.id,
                    UsuarioEditarDto(f.nombre.trim(), f.apellidos.trim().ifBlank { null }, f.rol, ficha.usuario.activo)
                )
            }
            terminar(r, if (ficha is FichaUsuario.Nuevo) "Empleado dado de alta" else "Cambios guardados", cerrar = true)
        }
    }

    fun pedirDesactivar() = _estado.update { it.copy(confirmarDesactivar = true) }
    fun cancelarDesactivar() = _estado.update { it.copy(confirmarDesactivar = false) }

    /** Desactiva al usuario de la ficha: pierde el acceso al momento. */
    fun confirmarDesactivar() {
        val usuario = (_estado.value.ficha as? FichaUsuario.Existente)?.usuario ?: return
        _estado.update { it.copy(confirmarDesactivar = false, enviando = true) }
        viewModelScope.launch { terminar(repo.desactivar(usuario.id), "${usuario.nombreCompleto} ya no puede acceder", cerrar = false) }
    }

    /** Vuelve a dar acceso a un usuario desactivado. */
    fun reactivar() {
        val usuario = (_estado.value.ficha as? FichaUsuario.Existente)?.usuario ?: return
        _estado.update { it.copy(enviando = true) }
        viewModelScope.launch {
            val r = repo.editar(usuario.id, UsuarioEditarDto(usuario.nombre, usuario.apellidos, usuario.rol, activo = true))
            terminar(r, "${usuario.nombreCompleto} vuelve a tener acceso", cerrar = false)
        }
    }

    fun avisoMostrado() = _estado.update { it.copy(aviso = null) }

    /** Tras una acción: si va bien, aviso y lista actualizada; si no, errores en la ficha. */
    private suspend fun terminar(r: ResultadoAccion<*>, mensajeOk: String, cerrar: Boolean) {
        when (r) {
            is ResultadoAccion.Ok -> {
                _estado.update { it.copy(enviando = false, aviso = mensajeOk, ficha = if (cerrar) null else it.ficha) }
                cargar()
            }
            is ResultadoAccion.Error -> {
                if (r.sesionCaducada) auth.sesionCaducada()
                _estado.update { it.copy(enviando = false, errores = r.campos, errorGeneral = r.mensaje.takeIf { r.campos.isEmpty() }) }
            }
        }
    }

    /** Mismas reglas que el backend, para avisar sin esperar al servidor. */
    private fun validar(f: FormularioUsuario, nuevo: Boolean): Map<String, String> = buildMap {
        if (f.nombre.isBlank()) put("nombre", "El nombre es obligatorio")
        if (f.nombre.length > 100) put("nombre", "Máximo 100 caracteres")
        if (f.apellidos.length > 150) put("apellidos", "Máximo 150 caracteres")
        if (nuevo) {
            if (!EMAIL.matches(f.email.trim())) put("email", "No es un correo electrónico válido")
            when {
                f.password.length < 8 -> put("password", "Mínimo 8 caracteres")
                !f.password.any { it.isLetter() } || !f.password.any { it.isDigit() } ->
                    put("password", "Debe tener al menos una letra y un número")
            }
        }
    }

    private companion object {
        val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
    }
}
