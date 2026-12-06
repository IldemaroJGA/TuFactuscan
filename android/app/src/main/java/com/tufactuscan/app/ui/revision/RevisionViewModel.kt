package com.tufactuscan.app.ui.revision

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tufactuscan.app.data.remote.dto.ProveedorDto
import com.tufactuscan.app.data.repositorio.AuthRepository
import com.tufactuscan.app.data.repositorio.ProveedorRepository
import com.tufactuscan.app.data.repositorio.Resultado
import com.tufactuscan.app.escaner.Captura
import com.tufactuscan.app.escaner.LectorPdf
import com.tufactuscan.app.escaner.Origen
import com.tufactuscan.app.escaner.cargarImagen
import com.tufactuscan.app.ocr.DatosExtraidos
import com.tufactuscan.app.ocr.ExtractorDatos
import com.tufactuscan.app.ocr.LectorTexto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

/** Fase de la pantalla: leyendo el documento, lista para revisar o error al leerlo. */
enum class Fase { PROCESANDO, REVISANDO, ERROR }

/** Campos del formulario que pueden tener un error de validación. */
enum class Campo { NIF, PROVEEDOR, NUMERO, FECHA, BASE, IVA, TOTAL }

/** Lo que el usuario ve y corrige. Todo como texto, tal como se escribe en pantalla. */
data class Formulario(
    val tipo: String = "FACTURA",
    val nif: String = "",
    val nombreProveedor: String = "",
    val numero: String = "",
    val fecha: String = "",          // dd/mm/aaaa
    val base: String = "",
    val iva: String = "",
    val total: String = "",
    val observaciones: String = ""
)

/** Resultado de buscar el proveedor por el NIF. */
sealed interface EstadoProveedor {
    data object SinNif : EstadoProveedor
    data object Buscando : EstadoProveedor
    data class Encontrado(val proveedor: ProveedorDto) : EstadoProveedor
    data object Nuevo : EstadoProveedor                         // NIF válido que la empresa aún no tiene
    data class NoComprobado(val mensaje: String) : EstadoProveedor
}

/** Todo lo que la pantalla de revisión necesita para dibujarse. */
data class RevisionUiState(
    val fase: Fase = Fase.PROCESANDO,
    val paginas: List<Bitmap> = emptyList(),
    val origen: Origen = Origen.ESCANER,
    val textoOcr: String = "",
    val formulario: Formulario = Formulario(),
    val nifsDetectados: List<String> = emptyList(),
    val proveedor: EstadoProveedor = EstadoProveedor.SinNif,
    val errores: Map<Campo, String> = emptyMap(),
    val mensajeError: String? = null,    // fallo al leer el documento (fase ERROR)
    val aviso: String? = null            // mensaje temporal (se muestra en un snackbar)
)

/**
 * Lógica de la pantalla de revisión (patrón MVVM).
 *
 * Uso: se crea con la [captura] recién escaneada o elegida. Al crearse:
 * 1. Carga las imágenes (o convierte el PDF en imágenes).
 * 2. Pasa el OCR a cada página y une el texto.
 * 3. Extrae los datos con ExtractorDatos y rellena el formulario.
 * 4. Busca el proveedor por el NIF leído.
 * El usuario corrige lo que haga falta; [guardar] valida el formulario.
 * (El guardado como borrador y la subida al servidor llegan en la parte A3.2.)
 */
class RevisionViewModel(
    private val captura: Captura?,
    private val contexto: Context,
    private val proveedores: ProveedorRepository,
    private val auth: AuthRepository
) : ViewModel() {

    private val _estado = MutableStateFlow(RevisionUiState(origen = captura?.origen ?: Origen.ESCANER))
    val estado: StateFlow<RevisionUiState> = _estado.asStateFlow()

    private val lector = LectorTexto()
    private var busquedaProveedor: Job? = null

    init {
        procesar()
    }

    /** Pasos 1 a 4: imágenes, OCR, extracción de datos y búsqueda del proveedor. */
    private fun procesar() {
        if (captura == null) {
            // Puede pasar si Android cerró la app mientras estaba en segundo plano
            _estado.update { it.copy(fase = Fase.ERROR, mensajeError = "Se ha perdido el documento escaneado. Vuelve a escanearlo.") }
            return
        }
        viewModelScope.launch {
            try {
                val paginas = withContext(Dispatchers.IO) {
                    when (captura.origen) {
                        Origen.PDF -> LectorPdf.paginas(contexto, requireNotNull(captura.pdf))
                        Origen.ESCANER -> captura.paginas.mapNotNull { cargarImagen(contexto, it) }
                    }
                }
                if (paginas.isEmpty()) error("El documento no tiene páginas que se puedan leer")
                _estado.update { it.copy(paginas = paginas) }

                val texto = paginas.map { lector.leer(it) }.joinToString("\n")
                val datos = withContext(Dispatchers.Default) { ExtractorDatos.extraer(texto) }

                _estado.update {
                    it.copy(
                        fase = Fase.REVISANDO,
                        textoOcr = texto,
                        formulario = formularioDesde(datos),
                        nifsDetectados = datos.nifsDetectados,
                        aviso = if (texto.isBlank()) "No se ha encontrado texto. Rellena los datos a mano." else null
                    )
                }
                buscarProveedor(_estado.value.formulario.nif, inmediato = true)
            } catch (e: Exception) {
                val motivo = if (e is SecurityException) "el PDF está protegido" else (e.message ?: "error desconocido")
                _estado.update { it.copy(fase = Fase.ERROR, mensajeError = "No se ha podido leer el documento: $motivo") }
            }
        }
    }

    // ------------------------------------------------------------ edición

    /**
     * Cambia el formulario. Uso desde la pantalla:
     *   viewModel.editar { copy(numero = nuevoTexto) }
     * Si cambia el NIF, vuelve a buscar el proveedor (tras una pausa al escribir).
     */
    fun editar(cambio: Formulario.() -> Formulario) {
        val antes = _estado.value.formulario
        val despues = antes.cambio()
        _estado.update { it.copy(formulario = despues, errores = it.errores - camposCambiados(antes, despues)) }
        if (despues.nif != antes.nif) buscarProveedor(despues.nif, inmediato = false)
    }

    /** Elige otro de los NIF leídos (por ejemplo, si el primero era el del cliente). */
    fun elegirNif(nif: String) = editar { copy(nif = nif, nombreProveedor = "") }

    fun avisoMostrado() = _estado.update { it.copy(aviso = null) }

    /** Busca el proveedor por NIF si el NIF es válido; si no, deja el estado en SinNif. */
    private fun buscarProveedor(nif: String, inmediato: Boolean) {
        busquedaProveedor?.cancel()
        val limpio = normalizarNif(nif)
        if (!ExtractorDatos.esNifValido(limpio)) {
            _estado.update { it.copy(proveedor = EstadoProveedor.SinNif) }
            return
        }
        busquedaProveedor = viewModelScope.launch {
            if (!inmediato) delay(500)   // espera a que el usuario termine de escribir
            _estado.update { it.copy(proveedor = EstadoProveedor.Buscando) }
            when (val r = proveedores.buscarPorNif(limpio)) {
                is Resultado.Ok -> _estado.update {
                    val encontrado = r.dato
                    it.copy(proveedor = if (encontrado != null) EstadoProveedor.Encontrado(encontrado) else EstadoProveedor.Nuevo)
                }
                is Resultado.Error -> {
                    if (r.sesionCaducada) auth.cerrarSesion()
                    _estado.update { it.copy(proveedor = EstadoProveedor.NoComprobado(r.mensaje)) }
                }
            }
        }
    }

    // ------------------------------------------------------------ validación

    /**
     * Valida el formulario y marca los errores campo a campo.
     * Devuelve true si se puede guardar.
     */
    fun validar(): Boolean {
        val f = _estado.value.formulario
        val errores = mutableMapOf<Campo, String>()

        val nif = normalizarNif(f.nif)
        if (nif.isNotEmpty() && !ExtractorDatos.esNifValido(nif)) errores[Campo.NIF] = "NIF/CIF no válido (revisa la letra o el dígito de control)"
        if (_estado.value.proveedor is EstadoProveedor.Nuevo && f.nombreProveedor.isBlank()) {
            errores[Campo.PROVEEDOR] = "Escribe el nombre del proveedor nuevo"
        }
        if (f.tipo == "FACTURA" && f.numero.isBlank()) errores[Campo.NUMERO] = "El número es obligatorio en una factura"
        if (f.numero.length > 50) errores[Campo.NUMERO] = "Máximo 50 caracteres"

        val fecha = leerFecha(f.fecha)
        when {
            f.fecha.isBlank() -> errores[Campo.FECHA] = "La fecha es obligatoria"
            fecha == null -> errores[Campo.FECHA] = "Fecha no válida (dd/mm/aaaa)"
            fecha.isAfter(LocalDate.now()) -> errores[Campo.FECHA] = "La fecha no puede ser futura"
        }

        validarImporte(f.base, obligatorio = false)?.let { errores[Campo.BASE] = it }
        validarImporte(f.iva, obligatorio = false)?.let { errores[Campo.IVA] = it }
        validarImporte(f.total, obligatorio = true)?.let { errores[Campo.TOTAL] = it }

        _estado.update { it.copy(errores = errores) }
        return errores.isEmpty()
    }

    /** Guardar: de momento solo valida. El borrador y la subida llegan en la parte A3.2. */
    fun guardar() {
        val aviso = if (validar()) "Datos correctos. El guardado se activará en la parte A3.2."
        else "Revisa los campos marcados en rojo"
        _estado.update { it.copy(aviso = aviso) }
    }

    /**
     * Aviso (no bloquea) si base + IVA no coincide con el total. Puede ser
     * correcto en facturas con retención de IRPF o recargo de equivalencia.
     */
    fun avisoCuadre(f: Formulario): String? {
        val base = ExtractorDatos.leerImporte(f.base) ?: return null
        val iva = ExtractorDatos.leerImporte(f.iva) ?: return null
        val total = ExtractorDatos.leerImporte(f.total) ?: return null
        val suma = base + iva
        return if ((suma - total).abs() > BigDecimal("0.02"))
            "Base + IVA = ${formatearImporte(suma)}, no coincide con el total. Revísalo (puede haber retención de IRPF)."
        else null
    }

    /** Libera las imágenes y el OCR al salir de la pantalla. */
    fun liberar() {
        busquedaProveedor?.cancel()
        _estado.update { it.copy(paginas = emptyList()) }
    }

    override fun onCleared() {
        lector.cerrar()
    }

    // ------------------------------------------------------------ utilidades

    private fun formularioDesde(d: DatosExtraidos) = Formulario(
        tipo = d.tipo,
        nif = d.nif.orEmpty(),
        nombreProveedor = d.nombreProveedor.orEmpty(),
        numero = d.numero.orEmpty(),
        fecha = d.fecha?.format(FORMATO_FECHA).orEmpty(),
        base = d.baseImponible?.let { formatearImporte(it) }.orEmpty(),
        iva = d.cuotaIva?.let { formatearImporte(it) }.orEmpty(),
        total = d.total?.let { formatearImporte(it) }.orEmpty()
    )

    /** Qué campos han cambiado, para quitarles el error mientras el usuario corrige. */
    private fun camposCambiados(a: Formulario, b: Formulario): Set<Campo> = buildSet {
        if (a.nif != b.nif) add(Campo.NIF)
        if (a.nombreProveedor != b.nombreProveedor) add(Campo.PROVEEDOR)
        if (a.numero != b.numero || a.tipo != b.tipo) add(Campo.NUMERO)
        if (a.fecha != b.fecha) add(Campo.FECHA)
        if (a.base != b.base) add(Campo.BASE)
        if (a.iva != b.iva) add(Campo.IVA)
        if (a.total != b.total) add(Campo.TOTAL)
    }

    private fun validarImporte(texto: String, obligatorio: Boolean): String? {
        if (texto.isBlank()) return if (obligatorio) "Obligatorio" else null
        val valor = ExtractorDatos.leerImporte(texto) ?: return "Importe no válido"
        return when {
            valor < BigDecimal.ZERO -> "No puede ser negativo"
            texto.substringAfterLast(',', "").length > 2 && '.' !in texto -> "Máximo 2 decimales"
            valor >= BigDecimal("10000000000") -> "Importe demasiado grande"
            else -> null
        }
    }

    companion object {
        private val FORMATO_FECHA: DateTimeFormatter =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT)

        /** "02/11/2026" -> LocalDate, o null si no es una fecha válida. También admite 2/11/2026. */
        fun leerFecha(texto: String): LocalDate? {
            val partes = texto.trim().split('/', '-', '.')
            if (partes.size != 3) return null
            val (d, m, a) = partes.map { it.toIntOrNull() ?: return null }
            return runCatching { LocalDate.of(if (a < 100) a + 2000 else a, m, d) }.getOrNull()
        }

        /** 605.00 -> "605,00" (como se escribe en España, sin separador de miles para poder editarlo). */
        fun formatearImporte(valor: BigDecimal): String = valor.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString().replace('.', ',')

        /** " b-12.345.674 " -> "B12345674". */
        fun normalizarNif(nif: String): String = nif.uppercase().replace(Regex("[^A-Z0-9]"), "")
    }
}
