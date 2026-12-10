package com.tufactuscan.app.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tufactuscan.app.data.remote.dto.ContactoDto
import com.tufactuscan.app.data.remote.dto.EmpresaDto
import com.tufactuscan.app.data.repositorio.AuthRepository
import com.tufactuscan.app.data.repositorio.EmpresaRepository
import com.tufactuscan.app.data.repositorio.ResultadoAccion
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Campos de contacto de la empresa (se cambian directamente). */
data class FormularioContacto(
    val nombreComercial: String = "",
    val email: String = "",
    val telefono: String = ""
)

/** Todo lo que la pantalla «Datos de la empresa» necesita para dibujarse. */
data class EmpresaUiState(
    val empresa: EmpresaDto? = null,
    val cargando: Boolean = true,                      // empieza cargando: la pantalla pide los datos al abrirse
    val error: String? = null,                         // no se ha podido cargar
    val contacto: FormularioContacto = FormularioContacto(),
    val erroresContacto: Map<String, String> = emptyMap(),
    val errorContacto: String? = null,
    val guardandoContacto: Boolean = false,
    val cambioAbierto: Boolean = false,                // trámite «Cambiar datos fiscales» abierto
    val aperturasCambio: Int = 0,                      // cada apertura empieza con un formulario nuevo
    val aviso: String? = null
)

/**
 * Lógica de «Datos de la empresa» (solo administrador, patrón MVVM).
 *
 * Uso: muestra los datos fiscales bloqueados (NIF, tipo de empresa, razón
 * social y domicilio fiscal), el contacto editable y el historial de cambios.
 * Los datos fiscales solo se cambian con el trámite protegido
 * ([abrirCambio] -> CambioFiscalViewModel). Necesita conexión.
 */
class EmpresaViewModel(
    private val repo: EmpresaRepository,
    private val auth: AuthRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(EmpresaUiState())
    val estado: StateFlow<EmpresaUiState> = _estado.asStateFlow()

    /** Descarga los datos de la empresa (la pantalla lo llama cada vez que se abre). */
    fun cargar() {
        _estado.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            when (val r = repo.consultar()) {
                is ResultadoAccion.Ok -> _estado.update { it.copy(cargando = false, empresa = r.dato, contacto = contactoDe(r.dato)) }
                is ResultadoAccion.Error -> {
                    if (r.sesionCaducada) auth.sesionCaducada()
                    _estado.update { it.copy(cargando = false, error = r.mensaje) }
                }
            }
        }
    }

    fun editarContacto(campo: String, cambio: FormularioContacto.() -> FormularioContacto) =
        _estado.update { it.copy(contacto = it.contacto.cambio(), erroresContacto = it.erroresContacto - campo, errorContacto = null) }

    fun guardarContacto() {
        val e = _estado.value
        if (e.guardandoContacto) return
        val c = e.contacto
        val errores = buildMap {
            if (!EMAIL.matches(c.email.trim())) put("email", "No es un correo electrónico válido")
            if (!TELEFONO.matches(c.telefono.replace(" ", ""))) put("telefono", "Teléfono no válido (9 cifras, con +34 opcional)")
            if (c.nombreComercial.length > 150) put("nombreComercial", "Máximo 150 caracteres")
        }
        if (errores.isNotEmpty()) {
            _estado.update { it.copy(erroresContacto = errores) }
            return
        }
        _estado.update { it.copy(guardandoContacto = true, errorContacto = null) }
        viewModelScope.launch {
            val datos = ContactoDto(c.nombreComercial.trim().ifBlank { null }, c.email.trim(), c.telefono.replace(" ", ""))
            when (val r = repo.cambiarContacto(datos)) {
                is ResultadoAccion.Ok -> _estado.update {
                    it.copy(guardandoContacto = false, empresa = r.dato, contacto = contactoDe(r.dato), aviso = "Datos de contacto guardados")
                }
                is ResultadoAccion.Error -> {
                    if (r.sesionCaducada) auth.sesionCaducada()
                    _estado.update {
                        it.copy(guardandoContacto = false, erroresContacto = r.campos, errorContacto = r.mensaje.takeIf { r.campos.isEmpty() })
                    }
                }
            }
        }
    }

    /** Abre el trámite protegido de cambio de datos fiscales. */
    fun abrirCambio() = _estado.update { it.copy(cambioAbierto = true, aperturasCambio = it.aperturasCambio + 1) }

    /** Cierra el trámite; si se ha registrado el cambio, [empresa] trae los datos y el historial nuevos. */
    fun cerrarCambio(empresa: EmpresaDto? = null) = _estado.update {
        if (empresa == null) it.copy(cambioAbierto = false)
        else it.copy(cambioAbierto = false, empresa = empresa, aviso = "Cambio de datos fiscales registrado")
    }

    fun avisoMostrado() = _estado.update { it.copy(aviso = null) }

    private fun contactoDe(e: EmpresaDto) = FormularioContacto(e.nombreComercial.orEmpty(), e.email.orEmpty(), e.telefono.orEmpty())

    private companion object {
        val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        val TELEFONO = Regex("^(\\+34)?[6789]\\d{8}$")
    }
}
