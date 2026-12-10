package com.tufactuscan.app.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tufactuscan.app.data.remote.dto.ProveedorDto
import com.tufactuscan.app.data.remote.dto.ProveedorRequestDto
import com.tufactuscan.app.data.repositorio.AuthRepository
import com.tufactuscan.app.data.repositorio.ProveedorRepository
import com.tufactuscan.app.data.repositorio.ResultadoAccion
import com.tufactuscan.app.ocr.ExtractorDatos
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Qué ficha está abierta: alta de un proveedor o edición de uno existente. */
sealed interface FichaProveedor {
    data object Nuevo : FichaProveedor
    data class Existente(val proveedor: ProveedorDto) : FichaProveedor
}

/** Campos del formulario de proveedor (solo el nombre es obligatorio). */
data class FormularioProveedor(
    val nombre: String = "",
    val nif: String = "",
    val email: String = "",
    val telefono: String = "",
    val direccion: String = ""
)

/** Todo lo que la pantalla de proveedores necesita para dibujarse. */
data class ProveedoresUiState(
    val proveedores: List<ProveedorDto> = emptyList(),
    val busqueda: String = "",
    val actualizando: Boolean = false,                 // descargando la lista del servidor
    val sinConexion: Boolean = false,                  // no se ha podido actualizar: se ve la copia del móvil
    val ficha: FichaProveedor? = null,
    val formulario: FormularioProveedor = FormularioProveedor(),
    val errores: Map<String, String> = emptyMap(),     // clave = campo del JSON ("nombre", "nif"...)
    val errorGeneral: String? = null,
    val enviando: Boolean = false,
    val confirmarBorrar: Boolean = false,
    val aviso: String? = null
)

/**
 * Lógica de la pantalla «Proveedores» (todos los usuarios, patrón MVVM).
 *
 * Uso:
 * - La lista y el buscador (nombre o NIF) salen de la copia del móvil, así
 *   que funcionan sin conexión. Al abrir la pantalla se actualiza desde el servidor.
 * - Crear y editar los puede hacer cualquiera; borrar, solo el administrador
 *   ([esAdmin]), con confirmación. Estos cambios necesitan conexión.
 * - Mismas reglas del NIF que en la revisión: debe ser válido (letra o dígito
 *   de control) y no puede ser el de tu empresa ([nifEmpresa]), que en las
 *   facturas es el cliente, nunca el proveedor.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProveedoresViewModel(
    private val repo: ProveedorRepository,
    private val auth: AuthRepository,
    val esAdmin: Boolean,
    private val nifEmpresa: String
) : ViewModel() {

    private val _estado = MutableStateFlow(ProveedoresUiState())
    val estado: StateFlow<ProveedoresUiState> = _estado.asStateFlow()

    private val textoBuscado = MutableStateFlow("")

    init {
        viewModelScope.launch {
            textoBuscado.flatMapLatest { repo.observar(it) }.collect { lista ->
                _estado.update { e ->
                    // La ficha abierta se refresca si el proveedor ha cambiado
                    val ficha = (e.ficha as? FichaProveedor.Existente)?.let { f ->
                        lista.find { it.id == f.proveedor.id }?.let { FichaProveedor.Existente(it) } ?: f
                    } ?: e.ficha
                    e.copy(proveedores = lista, ficha = ficha)
                }
            }
        }
    }

    /** Descarga la lista del servidor; sin conexión se sigue viendo la copia del móvil. */
    fun actualizar() {
        _estado.update { it.copy(actualizando = true) }
        viewModelScope.launch {
            val r = repo.actualizarDesdeServidor()
            if (r is ResultadoAccion.Error && r.sesionCaducada) auth.sesionCaducada()
            _estado.update { it.copy(actualizando = false, sinConexion = r is ResultadoAccion.Error) }
        }
    }

    fun buscar(texto: String) {
        _estado.update { it.copy(busqueda = texto) }
        textoBuscado.value = texto
    }

    fun nuevo() = _estado.update {
        it.copy(ficha = FichaProveedor.Nuevo, formulario = FormularioProveedor(), errores = emptyMap(), errorGeneral = null)
    }

    fun abrir(p: ProveedorDto) = _estado.update {
        it.copy(
            ficha = FichaProveedor.Existente(p),
            formulario = FormularioProveedor(p.nombre, p.nif.orEmpty(), p.email.orEmpty(), p.telefono.orEmpty(), p.direccion.orEmpty()),
            errores = emptyMap(), errorGeneral = null
        )
    }

    fun cerrarFicha() = _estado.update { it.copy(ficha = null, errores = emptyMap(), errorGeneral = null) }

    fun editar(campo: String, cambio: FormularioProveedor.() -> FormularioProveedor) =
        _estado.update { it.copy(formulario = it.formulario.cambio(), errores = it.errores - campo, errorGeneral = null) }

    fun guardar() {
        val e = _estado.value
        val ficha = e.ficha ?: return
        if (e.enviando) return
        val errores = validar(e.formulario)
        if (errores.isNotEmpty()) {
            _estado.update { it.copy(errores = errores) }
            return
        }
        val f = e.formulario
        val datos = ProveedorRequestDto(
            nombre = f.nombre.trim(),
            nif = normalizarNif(f.nif).ifBlank { null },
            email = f.email.trim().ifBlank { null },
            telefono = f.telefono.trim().ifBlank { null },
            direccion = f.direccion.trim().ifBlank { null }
        )
        _estado.update { it.copy(enviando = true, errorGeneral = null) }
        viewModelScope.launch {
            val r = when (ficha) {
                FichaProveedor.Nuevo -> repo.crear(datos)
                is FichaProveedor.Existente -> repo.editar(ficha.proveedor.id, datos)
            }
            terminar(r, if (ficha is FichaProveedor.Nuevo) "Proveedor dado de alta" else "Cambios guardados")
        }
    }

    fun pedirBorrar() = _estado.update { it.copy(confirmarBorrar = true) }
    fun cancelarBorrar() = _estado.update { it.copy(confirmarBorrar = false) }

    /** Borra el proveedor de la ficha (solo administrador). */
    fun confirmarBorrar() {
        val p = (_estado.value.ficha as? FichaProveedor.Existente)?.proveedor ?: return
        _estado.update { it.copy(confirmarBorrar = false, enviando = true) }
        viewModelScope.launch { terminar(repo.borrar(p.id), "Proveedor ${p.nombre} borrado") }
    }

    fun avisoMostrado() = _estado.update { it.copy(aviso = null) }

    private suspend fun terminar(r: ResultadoAccion<*>, mensajeOk: String) {
        when (r) {
            is ResultadoAccion.Ok -> _estado.update { it.copy(enviando = false, aviso = mensajeOk, ficha = null) }
            is ResultadoAccion.Error -> {
                if (r.sesionCaducada) auth.sesionCaducada()
                _estado.update { it.copy(enviando = false, errores = r.campos, errorGeneral = r.mensaje.takeIf { r.campos.isEmpty() }) }
            }
        }
    }

    /** Mismas reglas que el backend y que la revisión de documentos. */
    private fun validar(f: FormularioProveedor): Map<String, String> = buildMap {
        if (f.nombre.isBlank()) put("nombre", "El nombre es obligatorio")
        if (f.nombre.length > 150) put("nombre", "Máximo 150 caracteres")
        val nif = normalizarNif(f.nif)
        when {
            nif.isEmpty() -> Unit
            !ExtractorDatos.esNifValido(nif) -> put("nif", "NIF/CIF no válido (revisa la letra o el dígito de control)")
            nif == nifEmpresa -> put("nif", "El NIF $nif es el de tu empresa: en las facturas figura como cliente, no como proveedor")
        }
        if (f.email.isNotBlank() && !EMAIL.matches(f.email.trim())) put("email", "No es un correo electrónico válido")
        if (f.telefono.length > 20) put("telefono", "Máximo 20 caracteres")
        if (f.direccion.length > 255) put("direccion", "Máximo 255 caracteres")
    }

    private companion object {
        val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

        /** " b-12.345.674 " -> "B12345674". */
        fun normalizarNif(nif: String): String = nif.uppercase().replace(Regex("[^A-Z0-9]"), "")
    }
}
