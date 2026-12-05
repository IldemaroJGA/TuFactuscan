package com.tufactuscan.app.ui.documentos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tufactuscan.app.data.remote.dto.DocumentoResumenDto
import com.tufactuscan.app.data.repositorio.AuthRepository
import com.tufactuscan.app.data.repositorio.DocumentoRepository
import com.tufactuscan.app.data.repositorio.Resultado
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Filtros rápidos del listado (los chips de la parte superior). */
enum class Filtro(val etiqueta: String, val tipo: String?, val estado: String?) {
    TODOS("Todos", null, null),
    FACTURAS("Facturas", "FACTURA", null),
    ALBARANES("Albaranes", "ALBARAN", null),
    PENDIENTES("Pendientes", null, "PENDIENTE")
}

/** Todo lo que la pantalla de documentos necesita para dibujarse. */
data class DocumentosUiState(
    val documentos: List<DocumentoResumenDto> = emptyList(),
    val filtro: Filtro = Filtro.TODOS,
    val busqueda: String = "",
    val seleccionado: DocumentoResumenDto? = null,
    val cargando: Boolean = false,
    val error: String? = null
)

/**
 * Lógica del listado de documentos (patrón MVVM).
 *
 * Uso: al crearse descarga el listado. Cambiar el filtro o la búsqueda
 * vuelve a pedirlo al servidor. Si el servidor responde que la sesión ha
 * caducado, cierra la sesión y la app vuelve sola al login.
 */
class DocumentosViewModel(
    private val documentos: DocumentoRepository,
    private val auth: AuthRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(DocumentosUiState())
    val estado: StateFlow<DocumentosUiState> = _estado.asStateFlow()

    /** Búsqueda en curso; se cancela si el usuario sigue escribiendo. */
    private var busquedaPendiente: Job? = null

    init {
        cargar()
    }

    /** Vuelve a descargar el listado con los filtros actuales. */
    fun cargar() {
        val actual = _estado.value
        _estado.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            when (val r = documentos.listar(actual.filtro.tipo, actual.filtro.estado, actual.busqueda)) {
                is Resultado.Ok -> _estado.update { e ->
                    // Se mantiene la selección si el documento sigue en la lista
                    val sel = e.seleccionado?.let { s -> r.dato.find { it.id == s.id } }
                    e.copy(documentos = r.dato, cargando = false, seleccionado = sel)
                }
                is Resultado.Error -> {
                    if (r.sesionCaducada) auth.cerrarSesion()
                    _estado.update { it.copy(cargando = false, error = r.mensaje) }
                }
            }
        }
    }

    fun cambiarFiltro(filtro: Filtro) {
        _estado.update { it.copy(filtro = filtro) }
        cargar()
    }

    /** Espera 400 ms tras la última tecla antes de buscar, para no lanzar una petición por letra. */
    fun cambiarBusqueda(texto: String) {
        _estado.update { it.copy(busqueda = texto) }
        busquedaPendiente?.cancel()
        busquedaPendiente = viewModelScope.launch {
            delay(400)
            cargar()
        }
    }

    fun seleccionar(documento: DocumentoResumenDto?) = _estado.update { it.copy(seleccionado = documento) }

    fun cerrarSesion() {
        viewModelScope.launch { auth.cerrarSesion() }
    }
}
