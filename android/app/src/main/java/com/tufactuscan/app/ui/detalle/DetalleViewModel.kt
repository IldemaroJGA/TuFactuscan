package com.tufactuscan.app.ui.detalle

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tufactuscan.app.data.remote.dto.DocumentoDetalleDto
import com.tufactuscan.app.data.remote.dto.DocumentoResumenDto
import com.tufactuscan.app.util.Formato
import com.tufactuscan.app.data.repositorio.AuthRepository
import com.tufactuscan.app.data.repositorio.DocumentoRepository
import com.tufactuscan.app.data.repositorio.Resultado
import com.tufactuscan.app.escaner.LectorPdf
import com.tufactuscan.app.escaner.cargarImagen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Todo lo que la pantalla de detalle necesita para dibujarse. */
data class DetalleUiState(
    val documento: DocumentoDetalleDto? = null,
    val cargando: Boolean = true,
    val error: String? = null,          // el documento no está en el móvil
    val guardando: Boolean = false,     // cambio de estado en curso
    val aviso: String? = null,          // fallo al cambiar el estado
    // «Documento original»: páginas escaneadas o del PDF
    val paginas: List<Bitmap> = emptyList(),
    val cargandoOriginal: Boolean = false,
    val errorOriginal: String? = null,
    // Vinculación de albaranes (solo ADMIN, con conexión)
    val selector: SelectorAlbaranes? = null,           // selector «Vincular albaranes» abierto
    val quitando: DocumentoResumenDto? = null,         // albarán pendiente de confirmar que se quita
    val mensajeVinculo: String? = null,                // resultado de la última vinculación
    val errorVinculo: String? = null                   // fallo al quitar un albarán
)

/**
 * Estado del selector «Vincular albaranes».
 * [candidatos]: albaranes del mismo proveedor, sin factura y ya enviados.
 * [marcados]: ids del servidor de los albaranes elegidos.
 */
data class SelectorAlbaranes(
    val candidatos: List<DocumentoResumenDto> = emptyList(),
    val marcados: Set<Long> = emptySet(),
    val enviando: Boolean = false,
    val error: String? = null
)

/**
 * Lógica de la pantalla de detalle de un documento (patrón MVVM).
 *
 * Uso: se crea uno por documento (la clave del ViewModel incluye su uuid).
 * Lee el documento de la copia local, así se puede consultar sin conexión,
 * y se actualiza solo si cambia (por ejemplo, tras una descarga). Además:
 * - Carga el documento original (páginas o PDF). Si solo está en el servidor,
 *   lo descarga una vez y lo guarda para verlo después sin conexión.
 * - Un ADMIN puede cambiar su estado con [cambiarEstado] (necesita conexión).
 * - Un documento rechazado que solo está en el dispositivo se puede [descartar].
 * - En una factura, un ADMIN puede vincular albaranes del mismo proveedor
 *   ([abrirVincular], [vincular]) y quitarlos ([pedirQuitar]); necesita conexión.
 */
class DetalleViewModel(
    private val uuid: String,
    private val documentos: DocumentoRepository,
    private val auth: AuthRepository,
    private val contexto: Context
) : ViewModel() {

    private val _estado = MutableStateFlow(DetalleUiState())
    val estado: StateFlow<DetalleUiState> = _estado.asStateFlow()

    /** Ficheros cuyas páginas ya se han cargado (para no repetir la carga cada vez que el documento cambia). */
    private var ficherosCargados: List<Long> = emptyList()
    private var cargaOriginal: Job? = null

    init {
        viewModelScope.launch {
            documentos.observarDetalle(uuid).collect { doc ->
                _estado.update {
                    it.copy(
                        documento = doc, cargando = false,
                        error = if (doc == null) "Este documento ya no está en el dispositivo" else null
                    )
                }
                if (doc != null) cargarOriginal(doc)
            }
        }
    }

    /** Carga las páginas del documento original si han cambiado sus ficheros. */
    private fun cargarOriginal(doc: DocumentoDetalleDto) {
        val ficheros = doc.ficheros.orEmpty().sortedBy { it.pagina }
        val claves = ficheros.map { it.id * 100 + it.pagina }
        if (ficheros.isEmpty() || claves == ficherosCargados) return
        ficherosCargados = claves
        cargaOriginal?.cancel()
        cargaOriginal = viewModelScope.launch {
            _estado.update { it.copy(cargandoOriginal = true, errorOriginal = null) }
            val paginas = mutableListOf<Bitmap>()
            var error: String? = null
            for (f in ficheros) {
                when (val r = documentos.ficheroLocal(uuid, f)) {
                    is Resultado.Ok -> paginas += withContext(Dispatchers.IO) {
                        val uri = Uri.fromFile(r.dato)
                        if (f.pdf) LectorPdf.paginas(contexto, uri) else listOfNotNull(cargarImagen(contexto, uri))
                    }
                    is Resultado.Error -> {
                        if (r.sesionCaducada) auth.sesionCaducada()
                        error = r.mensaje
                        ficherosCargados = emptyList()   // se reintentará al volver a abrir o al sincronizar
                    }
                }
            }
            _estado.update { it.copy(paginas = paginas, cargandoOriginal = false, errorOriginal = error) }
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

    /** Vuelve a intentar cargar el documento original (p. ej. sin conexión la primera vez). */
    fun reintentarOriginal() {
        ficherosCargados = emptyList()
        _estado.value.documento?.let { cargarOriginal(it) }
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

    /** Borra del dispositivo un documento que no ha llegado al servidor. [alTerminar] vuelve a la lista. */
    fun descartar(alTerminar: () -> Unit) {
        viewModelScope.launch {
            documentos.descartar(uuid)
            alTerminar()
        }
    }

    // ------------------------------------------------------------ vinculación de albaranes

    /** Abre el selector con los albaranes que se pueden vincular a esta factura. */
    fun abrirVincular() {
        val doc = _estado.value.documento ?: return
        val proveedorId = doc.proveedorId ?: return
        _estado.update { it.copy(selector = SelectorAlbaranes(), mensajeVinculo = null, errorVinculo = null) }
        viewModelScope.launch {
            val candidatos = documentos.albaranesParaVincular(proveedorId)
            _estado.update { e -> e.selector?.let { e.copy(selector = it.copy(candidatos = candidatos)) } ?: e }
        }
    }

    fun cerrarVincular() = _estado.update { it.copy(selector = null) }

    /** Marca o desmarca un albarán en el selector. */
    fun marcar(albaranId: Long) = _estado.update { e ->
        val s = e.selector ?: return@update e
        val marcados = if (albaranId in s.marcados) s.marcados - albaranId else s.marcados + albaranId
        e.copy(selector = s.copy(marcados = marcados, error = null))
    }

    /** Vincula los albaranes marcados en el servidor y cierra el selector. */
    fun vincular() {
        val doc = _estado.value.documento ?: return
        val s = _estado.value.selector ?: return
        if (s.enviando || s.marcados.isEmpty()) return
        _estado.update { it.copy(selector = s.copy(enviando = true, error = null)) }
        viewModelScope.launch {
            when (val r = documentos.vincularAlbaranes(doc.id, doc.numero, s.marcados.toList())) {
                is Resultado.Ok -> _estado.update {
                    it.copy(selector = null, mensajeVinculo = mensajeCuadre(r.dato.cuadra, r.dato.diferencia))
                }
                is Resultado.Error -> {
                    if (r.sesionCaducada) auth.sesionCaducada()
                    _estado.update { e -> e.copy(selector = e.selector?.copy(enviando = false, error = r.mensaje)) }
                }
            }
        }
    }

    /** Pide confirmación antes de quitar un albarán de la factura. */
    fun pedirQuitar(albaran: DocumentoResumenDto) = _estado.update { it.copy(quitando = albaran, errorVinculo = null) }

    fun cancelarQuitar() = _estado.update { it.copy(quitando = null) }

    /** Quita el albarán confirmado de la factura (no lo borra). */
    fun confirmarQuitar() {
        val doc = _estado.value.documento ?: return
        val albaran = _estado.value.quitando ?: return
        _estado.update { it.copy(quitando = null) }
        viewModelScope.launch {
            when (val r = documentos.desvincularAlbaran(doc.id, albaran.id)) {
                is Resultado.Ok -> _estado.update {
                    it.copy(mensajeVinculo = "Albarán ${albaran.numero ?: ""} quitado de la factura. " +
                        mensajeCuadre(r.dato.cuadra, r.dato.diferencia))
                }
                is Resultado.Error -> {
                    if (r.sesionCaducada) auth.sesionCaducada()
                    _estado.update { it.copy(errorVinculo = r.mensaje) }
                }
            }
        }
    }

    /** Texto del resultado: si la suma de los albaranes cuadra con la factura o cuánto se desvía. */
    private fun mensajeCuadre(cuadra: Boolean, diferencia: java.math.BigDecimal?): String = when {
        cuadra -> "Los albaranes cuadran con el total de la factura."
        diferencia == null -> "Los albaranes no cuadran con el total de la factura."
        diferencia.signum() > 0 -> "Los albaranes suman ${Formato.euros(diferencia)} más que la factura."
        else -> "A los albaranes les faltan ${Formato.euros(diferencia.abs())} para llegar al total de la factura."
    }

    /** Libera las imágenes al cerrar el detalle. */
    override fun onCleared() {
        _estado.update { it.copy(paginas = emptyList()) }
    }
}
