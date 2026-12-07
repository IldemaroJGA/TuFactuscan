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
    val error: String? = null,          // el documento no está en el móvil
    val guardando: Boolean = false,     // cambio de estado en curso
    val aviso: String? = null           // fallo al cambiar el estado
)

/**
 * Lógica de la pantalla de detalle de un documento (patrón MVVM).
 *
 * Uso: se crea uno por documento (la clave del ViewModel incluye su uuid).
 * Lee el documento de la copia local, así se puede consultar sin conexión,
 * y se actualiza solo si cambia (por ejemplo, tras una descarga). Un ADMIN
 * puede cambiar su estado con [cambiarEstado], que sí necesita conexión.
 */
class DetalleViewModel(
    private val uuid: String,
    private val documentos: DocumentoRepository,
    private val auth: AuthRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(DetalleUiState())
    val estado: StateFlow<DetalleUiState> = _estado.asStateFlow()

    init {
        viewModelScope.launch {
            documentos.observarDetalle(uuid).collect { doc ->
                _estado.update {
                    it.copy(
                        documento = doc, cargando = false,
                        error = if (doc == null) "Este documento ya no está en el dispositivo" else null
                    )
                }
            }
        }
    }

    /** «Reintentar»: descarga los cambios del servidor (el detalle se actualiza solo). */
    fun cargar() {
        _estado.update { it.copy(cargando = true) }
        viewModelScope.launch {
            val r = documentos.descargarCambios()
            if (r is Resultado.Error && r.sesionCaducada) auth.sesionCaducada()
            _estado.update { it.copy(cargando = false, error = (r as? Resultado.Error)?.mensaje ?: it.error) }
        }
    }

    /**
     * Cambia el estado del documento (solo ADMIN y con conexión).
     * [alTerminar] se llama si el cambio se ha guardado.
     */
    fun cambiarEstado(nuevo: String, alTerminar: () -> Unit) {
        val actual = _estado.value
        val doc = actual.documento ?: return
        if (actual.guardando || doc.estado == nuevo) return
        _estado.update { it.copy(guardando = true, aviso = null) }
        viewModelScope.launch {
            when (val r = documentos.cambiarEstado(doc.id, nuevo)) {
                is Resultado.Ok -> {
                    _estado.update { it.copy(guardando = false) }   // el documento nuevo llega por la copia local
                    alTerminar()
                }
                is Resultado.Error -> {
                    if (r.sesionCaducada) auth.sesionCaducada()
                    _estado.update { it.copy(guardando = false, aviso = r.mensaje) }
                }
            }
        }
    }
}
