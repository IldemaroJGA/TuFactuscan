package com.tufactuscan.app.ui.revision

import com.tufactuscan.app.data.local.Municipios
import com.tufactuscan.app.data.repositorio.DocumentoRepository
import com.tufactuscan.app.data.repositorio.NuevoDocumento
import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tufactuscan.app.data.remote.dto.ProveedorDto
import com.tufactuscan.app.data.repositorio.AuthRepository
import com.tufactuscan.app.data.repositorio.ProveedorRepository
import com.tufactuscan.app.data.repositorio.Resultado
import com.tufactuscan.app.data.sesion.VersionFiscal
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
import kotlinx.coroutines.flow.first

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

/**
 * Datos de la empresa del usuario como CLIENTE de las facturas (salen de la sesión).
 * Uso: en una factura recibida, la empresa es el cliente: su NIF y su domicilio
 * fiscal deben aparecer en ella, y su NIF nunca es el del proveedor.
 * Vacíos si la sesión se inició antes de este cambio (hay que volver a entrar).
 * [historial] son las versiones del domicilio fiscal: cada factura se compara
 * con la vigente en su fecha ([vigenteEn]).
 */
data class DatosCliente(
    val nif: String,
    val codigoPostal: String,
    val municipio: String,
    val historial: List<VersionFiscal> = emptyList()
) {
    /**
     * Domicilio fiscal vigente en la fecha de la factura: la versión con la
     * fecha «válido desde» más reciente que no pasa de [fecha]. Si la factura
     * es anterior a todas, la primera; si no hay fecha o historial, los datos
     * vigentes hoy. Así un traslado no hace saltar avisos en facturas antiguas.
     */
    fun vigenteEn(fecha: LocalDate?): DatosCliente {
        if (fecha == null || historial.isEmpty()) return this
        val versiones = historial
            .mapNotNull { v -> runCatching { LocalDate.parse(v.validoDesde.take(10)) }.getOrNull()?.let { it to v } }
            .sortedBy { it.first }
        if (versiones.isEmpty()) return this
        val elegida = versiones.lastOrNull { !it.first.isAfter(fecha) }?.second ?: versiones.first().second
        return copy(codigoPostal = elegida.codigoPostal, municipio = elegida.municipio)
    }
}

/**
 * Resultado de comparar la factura con los datos de la empresa.
 * null = no se ha podido comprobar (faltan los datos de la empresa en la sesión).
 */
data class ComprobacionCliente(val nifEncontrado: Boolean?, val domicilioEncontrado: Boolean?, val cliente: DatosCliente) {
    /** Avisos que quien escanea debe verificar antes de guardar. */
    val avisos: List<String>
        get() = buildList {
            if (nifEncontrado == false) add("El NIF de tu empresa (${cliente.nif}) no aparece en este documento.")
            if (domicilioEncontrado == false) {
                add("El domicilio fiscal de tu empresa (${cliente.codigoPostal} ${cliente.municipio}) no aparece en este documento.")
            }
        }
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
    val aviso: String? = null,           // mensaje temporal (se muestra en un snackbar)
    val guardando: Boolean = false,      // guardando en el dispositivo
    val guardado: Boolean = false,       // ya guardado: la pantalla vuelve al listado
    val corrigiendo: Boolean = false,                   // se está corrigiendo un documento ya guardado (rechazado)
    val cliente: ComprobacionCliente? = null,           // ¿la factura es de tu empresa?
    val confirmarAvisos: List<String>? = null           // avisos que hay que confirmar antes de guardar
)

/**
 * Lógica de la pantalla de revisión (patrón MVVM).
 *
 * Uso: se crea con la [captura] recién escaneada o elegida. Al crearse:
 * 1. Carga las imágenes (o convierte el PDF en imágenes).
 * 2. Pasa el OCR a cada página y une el texto.
 * 3. Extrae los datos con ExtractorDatos y rellena el formulario.
 * 4. Comprueba que la factura es de tu empresa (su NIF y su domicilio fiscal
 *    aparecen como cliente) y descarta su NIF como NIF del proveedor.
 * 5. Busca el proveedor por el NIF leído.
 * El usuario corrige lo que haga falta y [guardar] valida el formulario y
 * guarda el documento en el dispositivo (con sus páginas o su PDF) como
 * pendiente de enviar. Funciona sin conexión.
 */
class RevisionViewModel(
    private val captura: Captura?,
    private val contexto: Context,
    private val proveedores: ProveedorRepository,
    private val documentos: DocumentoRepository,
    private val auth: AuthRepository,
    private val usuarioNombre: String,
    private val empresa: DatosCliente,
    /** uuid del documento guardado que se corrige (rechazado por el servidor); null = documento nuevo. */
    private val uuidCorregir: String? = null
) : ViewModel() {

    private val _estado = MutableStateFlow(
        RevisionUiState(origen = captura?.origen ?: Origen.ESCANER, corrigiendo = uuidCorregir != null)
    )
    val estado: StateFlow<RevisionUiState> = _estado.asStateFlow()

    private val lector = LectorTexto()
    private var busquedaProveedor: Job? = null
    /** Todos los NIF leídos por el OCR (también el de la empresa): para repetir la comprobación del cliente. */
    private var nifsLeidos: List<String> = emptyList()

    init {
        procesar()
    }

    /** Pasos 1 a 4: imágenes, OCR, extracción de datos y búsqueda del proveedor. */
    private fun procesar() {
        if (uuidCorregir != null) {
            procesarCorreccion(uuidCorregir)
            return
        }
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

                // Regla de negocio: el NIF de tu empresa es el del cliente, nunca el del proveedor
                nifsLeidos = datos.nifsDetectados
                val otrosNif = datos.nifsDetectados.filter { it != empresa.nif }
                val nifProveedor = datos.nif?.takeIf { it != empresa.nif } ?: otrosNif.firstOrNull()
                _estado.update {
                    it.copy(
                        fase = Fase.REVISANDO,
                        textoOcr = texto,
                        formulario = formularioDesde(datos).copy(nif = nifProveedor.orEmpty()),
                        nifsDetectados = otrosNif,
                        cliente = comprobarCliente(texto, datos.nifsDetectados, datos.fecha),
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

    /**
     * Modo «corregir»: carga los datos y las páginas ya guardados del
     * documento (sin repetir el OCR) y marca en rojo lo que hay que corregir.
     */
    private fun procesarCorreccion(uuid: String) {
        viewModelScope.launch {
            try {
                val doc = documentos.observarDetalle(uuid).first() ?: error("El documento ya no está en el dispositivo")
                val guardada = documentos.capturaGuardada(uuid)
                val paginas = withContext(Dispatchers.IO) {
                    when {
                        guardada == null -> emptyList()
                        guardada.origen == Origen.PDF -> LectorPdf.paginas(contexto, requireNotNull(guardada.pdf))
                        else -> guardada.paginas.mapNotNull { cargarImagen(contexto, it) }
                    }
                }
                val texto = doc.textoOcr.orEmpty()
                val leidos = withContext(Dispatchers.Default) { ExtractorDatos.extraer(texto).nifsDetectados }
                nifsLeidos = leidos
                val fechaDoc = doc.fechaEmision?.let { f -> runCatching { LocalDate.parse(f.take(10)) }.getOrNull() }
                _estado.update {
                    it.copy(
                        fase = Fase.REVISANDO,
                        origen = guardada?.origen ?: Origen.ESCANER,
                        paginas = paginas,
                        textoOcr = texto,
                        formulario = Formulario(
                            tipo = doc.tipo,
                            nif = doc.proveedorNif.orEmpty(),
                            nombreProveedor = doc.proveedorNombre.orEmpty(),
                            numero = doc.numero.orEmpty(),
                            fecha = doc.fechaEmision?.let { f -> runCatching { LocalDate.parse(f).format(FORMATO_FECHA) }.getOrNull() }.orEmpty(),
                            base = doc.baseImponible?.let { v -> formatearImporte(v) }.orEmpty(),
                            iva = doc.cuotaIva?.let { v -> formatearImporte(v) }.orEmpty(),
                            total = doc.total?.let { v -> formatearImporte(v) }.orEmpty(),
                            observaciones = doc.observaciones.orEmpty()
                        ),
                        nifsDetectados = leidos.filter { n -> n != empresa.nif && n != normalizarNif(doc.proveedorNif.orEmpty()) },
                        cliente = comprobarCliente(texto, leidos, fechaDoc),
                        aviso = doc.mensajeSync?.let { m -> "Motivo del rechazo: $m" }
                    )
                }
                validar()   // marca en rojo el campo que hay que corregir
                buscarProveedor(_estado.value.formulario.nif, inmediato = true)
            } catch (e: Exception) {
                _estado.update { it.copy(fase = Fase.ERROR, mensajeError = "No se ha podido abrir el documento: ${e.message ?: "error desconocido"}") }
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
        // Otra fecha puede corresponder a otro domicilio fiscal de la empresa: se repite la comprobación
        val fechaNueva = leerFecha(despues.fecha)
        if (despues.fecha != antes.fecha && fechaNueva != null && _estado.value.cliente != null) {
            _estado.update { it.copy(cliente = comprobarCliente(it.textoOcr, nifsLeidos, fechaNueva)) }
        }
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
                    if (r.sesionCaducada) auth.sesionCaducada()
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
        if (nif.isNotEmpty() && nif == empresa.nif) {
            errores[Campo.NIF] = "El NIF $nif corresponde a tu empresa, que figura como cliente en la factura. Indica el NIF del proveedor que la emite."
        }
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

    /**
     * Valida y guarda el documento en el dispositivo como pendiente de enviar.
     * Si todo va bien, [RevisionUiState.guardado] pasa a true y la pantalla
     * vuelve al listado, donde el documento ya aparece.
     */
    fun guardar() {
        val actual = _estado.value
        if (actual.guardando || actual.guardado) return
        if (!validar()) {
            _estado.update { it.copy(aviso = "Revisa los campos marcados en rojo") }
            return
        }
        // Si la factura no parece de tu empresa, quien la escanea debe verificarlo y confirmar
        val avisos = actual.cliente?.avisos.orEmpty()
        if (avisos.isNotEmpty()) {
            _estado.update { it.copy(confirmarAvisos = avisos) }
            return
        }
        ejecutarGuardado()
    }

    /** El usuario ha comprobado el documento y confirma que quiere guardarlo pese a los avisos. */
    fun confirmarGuardado() {
        _estado.update { it.copy(confirmarAvisos = null) }
        ejecutarGuardado()
    }

    fun cancelarGuardado() = _estado.update { it.copy(confirmarAvisos = null) }

    /** Guarda en el dispositivo (los datos ya están validados). */
    private fun ejecutarGuardado() {
        if (_estado.value.guardando || _estado.value.guardado) return
        // Corrección de un documento ya guardado: se actualiza y vuelve a «Sin enviar»
        if (uuidCorregir != null) {
            _estado.update { it.copy(guardando = true) }
            viewModelScope.launch {
                when (val r = documentos.corregirBorrador(uuidCorregir, nuevoDocumento(_estado.value))) {
                    is Resultado.Ok -> _estado.update { it.copy(guardando = false, guardado = true) }
                    is Resultado.Error -> _estado.update { it.copy(guardando = false, aviso = r.mensaje) }
                }
            }
            return
        }
        val capturado = captura ?: run {
            _estado.update { it.copy(aviso = "Se ha perdido el documento escaneado. Vuelve a escanearlo.") }
            return
        }
        _estado.update { it.copy(guardando = true) }
        viewModelScope.launch {
            when (val r = documentos.guardarBorrador(nuevoDocumento(_estado.value), capturado)) {
                is Resultado.Ok -> _estado.update { it.copy(guardando = false, guardado = true) }
                is Resultado.Error -> _estado.update { it.copy(guardando = false, aviso = r.mensaje) }
            }
        }
    }

    /** Convierte el formulario (texto) en los datos que se guardan (fechas e importes). */
    private fun nuevoDocumento(e: RevisionUiState): NuevoDocumento {
        val f = e.formulario
        val encontrado = (e.proveedor as? EstadoProveedor.Encontrado)?.proveedor
        val nif = normalizarNif(f.nif).ifEmpty { null }
        return NuevoDocumento(
            tipo = f.tipo,
            numero = f.numero.trim().ifEmpty { null },
            fechaEmision = requireNotNull(leerFecha(f.fecha)),   // validar() ya ha comprobado que es correcta
            baseImponible = importe(f.base),
            cuotaIva = importe(f.iva),
            total = requireNotNull(importe(f.total)),
            proveedorId = encontrado?.id,
            proveedorNombre = encontrado?.nombre ?: f.nombreProveedor.trim().ifEmpty { null },
            proveedorNif = encontrado?.nif ?: nif,
            textoOcr = e.textoOcr.ifBlank { null },
            observaciones = f.observaciones.trim().ifEmpty { null },
            usuarioNombre = usuarioNombre
        )
    }

    /** "605,00" -> 605.00 con 2 decimales, o null si está vacío. */
    private fun importe(texto: String): BigDecimal? =
        ExtractorDatos.leerImporte(texto)?.setScale(2, java.math.RoundingMode.HALF_UP)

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

    /**
     * ¿Es la factura de tu empresa? Busca en el texto leído el NIF de la
     * empresa y su domicilio fiscal (código postal y municipio; la calle no,
     * porque se escribe de muchas formas y daría falsos avisos). El domicilio
     * es el vigente en la [fecha] de la factura (historial fiscal de la empresa).
     */
    private fun comprobarCliente(texto: String, nifsLeidos: List<String>, fecha: LocalDate?): ComprobacionCliente {
        val empresa = this.empresa.vigenteEn(fecha)   // domicilio vigente en la fecha de la factura
        val nifOk = if (empresa.nif.isBlank()) null
        else empresa.nif in nifsLeidos || normalizarNif(texto).contains(empresa.nif)
        val domicilioOk = if (empresa.codigoPostal.isBlank() || empresa.municipio.isBlank()) null
        else {
            val t = Municipios.simplificar(texto)
            // Los nombres bilingües ("Alicante/Alacant") valen en cualquiera de sus formas
            val municipioOk = empresa.municipio.split('/').any { t.contains(Municipios.simplificar(it.trim())) }
            t.contains(empresa.codigoPostal) && municipioOk
        }
        return ComprobacionCliente(nifOk, domicilioOk, empresa)
    }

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
