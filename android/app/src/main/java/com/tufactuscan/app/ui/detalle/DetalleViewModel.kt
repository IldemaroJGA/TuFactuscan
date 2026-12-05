package com.tufactuscan.app.ui.detalle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tufactuscan.app.data.remote.dto.DocumentoDetalleDto
import com.tufactuscan.app.data.repositorio.AuthRepository
import com.tufactuscan.app.data.repositorio.DocumentoRepository
import com.tufactuscan.app.data.repositorio.Resultado
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Todo lo que la pantalla de detalle necesita para dibujarse. */
data class DetalleUiState(
    val documento: DocumentoDetalleDto? = null,
    val cargando: Boolean = true,
    val error: String? = null,          // fallo al cargar el documento
    val guardando: Boolean = false,     // cambio de estado en curso
    val aviso: String? = null           // fallo al cambiar el estado
)

/**
 * Lógica de la pantalla de detalle de un documento (patrón MVVM).
 *
 * Uso: se crea uno por documento (la clave del ViewModel incluye su id) y
 * al crearse descarga el documento completo. Un ADMIN puede cambiar su
 * estado con [cambiarEstado]. Si la sesión ha caducado, la cierra y la app
 * vuelve sola al login, igual que el listado.
 */
class DetalleViewModel(
    private val id: Long,
    private val documentos: DocumentoRepository,
    private val auth: AuthRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(DetalleUiState())
    val estado: StateFlow<DetalleUiState> = _estado.asStateFlow()

    init {
        cargar()
    }

    /** Descarga (o vuelve a descargar) el documento. */
    fun cargar() {
        _estado.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            when (val r = documentos.detalle(id)) {
                is Resultado.Ok -> _estado.update { it.copy(documento = r.dato, cargando = false) }
                is Resultado.Error -> {
                    if (r.sesionCaducada) auth.cerrarSesion()
                    _estado.update { it.copy(cargando = false, error = r.mensaje) }
                }
            }
        }
    }

    /**
     * Cambia el estado del documento (solo ADMIN).
     * [alTerminar] se llama si el cambio se ha guardado, para que el listado se actualice.
     */
    fun cambiarEstado(nuevo: String, alTerminar: () -> Unit) {
        val actual = _estado.value
        if (actual.guardando || actual.documento?.estado == nuevo) return
        _estado.update { it.copy(guardando = true, aviso = null) }
        viewModelScope.launch {
            when (val r = documentos.cambiarEstado(id, nuevo)) {
                is Resultado.Ok -> {
                    _estado.update { it.copy(documento = r.dato, guardando = false) }
                    alTerminar()
                }
                is Resultado.Error -> {
                    if (r.sesionCaducada) auth.cerrarSesion()
                    _estado.update { it.copy(guardando = false, aviso = r.mensaje) }
                }
            }
        }
    }
}
