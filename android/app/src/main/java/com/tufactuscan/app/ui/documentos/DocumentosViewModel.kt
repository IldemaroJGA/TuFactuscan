package com.tufactuscan.app.ui.documentos

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tufactuscan.app.data.remote.dto.DocumentoResumenDto
import com.tufactuscan.app.data.repositorio.AuthRepository
import com.tufactuscan.app.data.repositorio.DocumentoRepository
import com.tufactuscan.app.data.repositorio.ResumenDocumentos
import com.tufactuscan.app.data.red.MonitorConexion
import com.tufactuscan.app.data.sync.FinSync
import com.tufactuscan.app.data.sync.Sincronizador
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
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
    val cargando: Boolean = false,              // sincronizando con el servidor (enviando y descargando)
    val conectado: Boolean = true,              // el dispositivo tiene red
    val error: String? = null,                  // la última descarga falló (se muestra lo guardado en el móvil)
    val sinEnviar: Int = 0,                     // documentos guardados en el móvil pendientes de enviar
    val aviso: String? = null,                  // mensaje temporal (snackbar)
    val confirmarCierre: Int? = null,           // nº de documentos sin enviar si se pide confirmar el cierre de sesión
    val resumen: ResumenDocumentos = ResumenDocumentos()   // tarjeta «Resumen» bajo la lista
)

/**
 * Lógica del listado de documentos (patrón MVVM) con modo sin conexión.
 *
 * Uso:
 * - La lista sale de la copia local (Room) y se actualiza sola cuando cambia:
 *   al guardar un escaneo, al descargar cambios o al cambiar un estado.
 * - Los filtros y la búsqueda se aplican en local, así funcionan sin red.
 * - [cargar] sincroniza (botón ⟳): envía lo pendiente y descarga lo que ha
 *   cambiado. Si no hay conexión, se avisa y se sigue trabajando con lo
 *   guardado; el envío automático lo hará WorkManager cuando vuelva la red.
 * - Si el servidor dice que la sesión ha caducado, se vuelve al login
 *   (sin borrar los documentos pendientes de enviar).
 */
class DocumentosViewModel(
    private val documentos: DocumentoRepository,
    private val sincronizador: Sincronizador,
    private val monitor: MonitorConexion,
    private val auth: AuthRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(DocumentosUiState())
    val estado: StateFlow<DocumentosUiState> = _estado.asStateFlow()

    /** Filtro y texto de búsqueda actuales; cada cambio vuelve a consultar la copia local. */
    private val consulta = MutableStateFlow(Filtro.TODOS to "")

    init {
        observarListado()
        viewModelScope.launch {
            documentos.observarSinEnviar().collect { n -> _estado.update { it.copy(sinEnviar = n) } }
        }
        viewModelScope.launch {
            documentos.observarResumen().collect { r -> _estado.update { it.copy(resumen = r) } }
        }
        viewModelScope.launch {
            monitor.conectado.collect { hayRed -> _estado.update { it.copy(conectado = hayRed) } }
        }
        cargar()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observarListado() {
        viewModelScope.launch {
            consulta
                .flatMapLatest { (filtro, texto) -> documentos.observarListado(filtro.tipo, filtro.estado, texto) }
                .collect { lista ->
                    _estado.update { e ->
                        // Se mantiene la selección si el documento sigue en la lista
                        val sel = e.seleccionado?.let { s -> lista.find { it.uuid == s.uuid } }
                        e.copy(documentos = lista, seleccionado = sel)
                    }
                }
        }
    }

    /** Sincroniza ahora: envía lo pendiente y descarga lo que ha cambiado en el servidor. */
    fun cargar() {
        if (_estado.value.cargando) return
        _estado.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            when (val fin = sincronizador.sincronizar()) {
                is FinSync.Ok -> _estado.update { it.copy(cargando = false, aviso = resumen(fin)) }
                is FinSync.Fallo -> {
                    if (fin.sesionCaducada) auth.sesionCaducada()
                    _estado.update { it.copy(cargando = false, error = fin.mensaje) }
                }
            }
        }
    }

    /** Mensaje tras sincronizar, solo si se ha enviado algo o algo ha sido rechazado. */
    private fun resumen(fin: FinSync.Ok): String? = when {
        fin.rechazados > 0 -> "${fin.rechazados} documento(s) rechazado(s) por el servidor. Ábrelos para ver el motivo."
        fin.enviados > 0 -> "${fin.enviados} documento(s) enviado(s) al servidor"
        else -> null
    }

    fun cambiarFiltro(filtro: Filtro) {
        _estado.update { it.copy(filtro = filtro) }
        consulta.value = filtro to _estado.value.busqueda
    }

    /** La búsqueda es local e instantánea: no hace falta esperar a que el usuario deje de escribir. */
    fun cambiarBusqueda(texto: String) {
        _estado.update { it.copy(busqueda = texto) }
        consulta.value = _estado.value.filtro to texto
    }

    fun seleccionar(documento: DocumentoResumenDto?) = _estado.update { it.copy(seleccionado = documento) }

    /** Muestra un mensaje temporal (por ejemplo, «Documento guardado»). */
    fun mostrarAviso(mensaje: String) = _estado.update { it.copy(aviso = mensaje) }

    fun avisoMostrado() = _estado.update { it.copy(aviso = null) }

    /**
     * Cerrar sesión borra la copia local. Si hay documentos sin enviar, se
     * pide confirmación antes, porque se perderían.
     */
    fun cerrarSesion() {
        viewModelScope.launch {
            val pendientes = auth.documentosSinEnviar()
            if (pendientes > 0) _estado.update { it.copy(confirmarCierre = pendientes) }
            else auth.cerrarSesion()
        }
    }

    fun confirmarCierreSesion() {
        _estado.update { it.copy(confirmarCierre = null) }
        viewModelScope.launch { auth.cerrarSesion() }
    }

    fun cancelarCierreSesion() = _estado.update { it.copy(confirmarCierre = null) }
}
