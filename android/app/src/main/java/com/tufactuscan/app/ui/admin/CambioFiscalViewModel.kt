package com.tufactuscan.app.ui.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tufactuscan.app.data.local.Municipio
import com.tufactuscan.app.data.local.Municipios
import com.tufactuscan.app.data.remote.dto.CambioFiscalDto
import com.tufactuscan.app.data.remote.dto.DatosFiscalesDto
import com.tufactuscan.app.data.remote.dto.EmpresaDto
import com.tufactuscan.app.data.repositorio.AuthRepository
import com.tufactuscan.app.data.repositorio.EmpresaRepository
import com.tufactuscan.app.data.repositorio.ResultadoAccion
import com.tufactuscan.app.ui.registro.FormaJuridicaOpcion
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Los dos pasos del trámite: rellenar los datos nuevos y confirmar con la contraseña. */
enum class PasoCambio { FORMULARIO, CONFIRMAR }

/** Datos nuevos del trámite. La fecha se escribe como dd/mm/aaaa. */
data class FormularioFiscal(
    val razonSocial: String = "",
    val formaJuridica: String = "",
    val direccion: String = "",
    val codigoPostal: String = "",
    val municipio: String = "",
    val provincia: String = "",
    val municipioDeLaLista: Boolean = false,          // elegido de la lista: la provincia viene con él
    val validoDesde: String = "",
    val motivo: String = "",
    val password: String = "",
    val confirmado: Boolean = false                   // «He comprobado que coincide con la escritura o el censo»
)

/** Un dato que cambia: cómo estaba y cómo queda (para la pantalla de confirmación). */
data class Diferencia(val dato: String, val antes: String, val despues: String)

/** Estado del trámite de cambio de datos fiscales. */
data class CambioFiscalUiState(
    val paso: PasoCambio = PasoCambio.FORMULARIO,
    val formulario: FormularioFiscal = FormularioFiscal(),
    val formasPermitidas: List<FormaJuridicaOpcion> = emptyList(),
    val sugerencias: List<Municipio> = emptyList(),
    val errores: Map<String, String> = emptyMap(),    // clave = campo del JSON ("validoDesde", "password"...)
    val errorGeneral: String? = null,
    val enviando: Boolean = false,
    val terminado: EmpresaDto? = null                  // registrado: la pantalla se cierra con los datos nuevos
)

/**
 * Lógica del trámite protegido «Cambiar datos fiscales» (solo administrador).
 *
 * Uso: se crea al abrir el trámite con los datos de la [empresa]. Dos pasos:
 * 1. FORMULARIO: razón social, tipo de empresa, domicilio fiscal (con las
 *    sugerencias de municipios del INE), fecha «válido desde» y motivo.
 * 2. CONFIRMAR: se ve qué cambia (antes y después), se escribe la contraseña
 *    y se marca que se ha comprobado con la escritura o el censo de Hacienda.
 * Reglas (las mismas que el backend, para avisar sin esperar al servidor):
 * - La fecha debe ser posterior a la del último cambio y como mucho un año vista.
 * - Un autónomo no puede pasar a sociedad ni al revés (cambia el NIF: es otra
 *   empresa); entre S.L. y S.A. sí (transformación, se conserva el NIF).
 * - Algo tiene que cambiar.
 */
class CambioFiscalViewModel(
    private val repo: EmpresaRepository,
    private val auth: AuthRepository,
    private val municipios: Municipios,
    empresa: EmpresaDto
) : ViewModel() {

    /** Última versión registrada (puede ser un cambio programado con fecha futura): la nueva debe ser posterior. */
    private val ultima: DatosFiscalesDto? = empresa.historial?.firstOrNull()
    private val fechaUltima: LocalDate? = ultima?.validoDesde?.let { runCatching { LocalDate.parse(it.take(10)) }.getOrNull() }
    private val formaActual: String? = ultima?.formaJuridica ?: empresa.formaJuridica
    private val nifEmpresa = empresa.nif

    private val _estado = MutableStateFlow(
        CambioFiscalUiState(
            formulario = FormularioFiscal(
                razonSocial = ultima?.razonSocial ?: empresa.razonSocial,
                formaJuridica = formaActual.orEmpty(),
                direccion = (ultima?.direccion ?: empresa.direccion).orEmpty(),
                codigoPostal = (ultima?.codigoPostal ?: empresa.codigoPostal).orEmpty(),
                municipio = (ultima?.municipio ?: empresa.municipio).orEmpty(),
                provincia = (ultima?.provincia ?: empresa.provincia).orEmpty(),
                municipioDeLaLista = true
            ),
            formasPermitidas = formasPermitidas(formaActual)
        )
    )
    val estado: StateFlow<CambioFiscalUiState> = _estado.asStateFlow()

    private var busquedaMunicipio: Job? = null

    /** Primera fecha que se puede elegir en el calendario: el día siguiente al último cambio registrado. */
    val primeraFechaValida: LocalDate? = fechaUltima?.plusDays(1)

    /** Texto de ayuda de la fecha: desde cuándo se puede poner. */
    val ayudaFecha: String = fechaUltima?.let { "Posterior al ${it.format(FECHA)} (último cambio registrado)" }
        ?: "Fecha desde la que valen los datos nuevos"

    fun editar(campo: String, cambio: FormularioFiscal.() -> FormularioFiscal) =
        _estado.update { it.copy(formulario = it.formulario.cambio(), errores = it.errores - campo, errorGeneral = null) }

    /** Escribir en el municipio busca sugerencias en la lista del INE (tras una breve pausa). */
    fun cambiarMunicipio(texto: String) {
        editar("municipio") { copy(municipio = texto, municipioDeLaLista = false, provincia = "") }
        busquedaMunicipio?.cancel()
        busquedaMunicipio = viewModelScope.launch {
            delay(250)
            val encontrados = municipios.buscar(texto)
            _estado.update { it.copy(sugerencias = encontrados) }
        }
    }

    /** Al tocar una sugerencia se rellenan el municipio y su provincia. */
    fun elegirMunicipio(m: Municipio) {
        busquedaMunicipio?.cancel()
        _estado.update {
            it.copy(
                formulario = it.formulario.copy(municipio = m.nombre, provincia = m.provincia, municipioDeLaLista = true),
                errores = it.errores - "municipio" - "provincia",
                sugerencias = emptyList()
            )
        }
    }

    /** Paso 1 -> 2: valida los datos nuevos y pasa a la confirmación. */
    fun continuar() {
        val errores = validarFormulario(_estado.value.formulario)
        if (errores.isNotEmpty()) {
            _estado.update { it.copy(errores = errores) }
            return
        }
        _estado.update { it.copy(paso = PasoCambio.CONFIRMAR, errores = emptyMap(), errorGeneral = null) }
    }

    /** Paso 2 -> 1: volver a editar sin perder lo escrito. */
    fun volverAEditar() = _estado.update { it.copy(paso = PasoCambio.FORMULARIO, errorGeneral = null) }

    /** Qué cambia respecto al último cambio registrado (para la confirmación). */
    fun diferencias(): List<Diferencia> {
        val f = _estado.value.formulario
        val antes = ultima ?: return emptyList()
        return buildList {
            if (f.razonSocial.trim() != antes.razonSocial) add(Diferencia("Razón social", antes.razonSocial, f.razonSocial.trim()))
            if (f.formaJuridica != antes.formaJuridica.orEmpty()) {
                add(Diferencia("Tipo de empresa", etiquetaForma(antes.formaJuridica), etiquetaForma(f.formaJuridica)))
            }
            val domicilioAntes = domicilio(antes.direccion, antes.codigoPostal, antes.municipio, antes.provincia)
            val domicilioDespues = domicilio(f.direccion.trim(), f.codigoPostal, f.municipio.trim(), f.provincia.trim())
            if (domicilioAntes != domicilioDespues) add(Diferencia("Domicilio fiscal", domicilioAntes, domicilioDespues))
        }
    }

    /** Paso 2: envía el cambio con la contraseña y la confirmación. */
    fun confirmar() {
        val e = _estado.value
        if (e.enviando) return
        val f = e.formulario
        val errores = buildMap {
            if (f.password.isBlank()) put("password", "Escribe tu contraseña para confirmar")
            if (!f.confirmado) put("confirmaDocumentacion", "Confirma que has comprobado los datos")
        }
        if (errores.isNotEmpty()) {
            _estado.update { it.copy(errores = errores) }
            return
        }
        val fecha = leerFecha(f.validoDesde) ?: return
        _estado.update { it.copy(enviando = true, errorGeneral = null) }
        viewModelScope.launch {
            val datos = CambioFiscalDto(
                razonSocial = f.razonSocial.trim(),
                formaJuridica = f.formaJuridica,
                direccion = f.direccion.trim(),
                codigoPostal = f.codigoPostal,
                municipio = f.municipio.trim(),
                provincia = f.provincia.trim(),
                validoDesde = fecha.toString(),           // ISO: 2027-01-01
                motivo = f.motivo.trim(),
                password = f.password,
                confirmaDocumentacion = true
            )
            when (val r = repo.cambiarDatosFiscales(datos)) {
                is ResultadoAccion.Ok -> _estado.update { it.copy(enviando = false, terminado = r.dato) }
                is ResultadoAccion.Error -> {
                    if (r.sesionCaducada) auth.sesionCaducada()
                    // Si el error es de los datos (no de la contraseña), se vuelve al paso 1 para corregirlo
                    val deConfirmacion = r.campos.keys.all { it == "password" || it == "confirmaDocumentacion" }
                    _estado.update {
                        it.copy(
                            enviando = false,
                            errores = r.campos,
                            errorGeneral = r.mensaje.takeIf { r.campos.isEmpty() },
                            paso = if (deConfirmacion) PasoCambio.CONFIRMAR else PasoCambio.FORMULARIO,
                            formulario = it.formulario.copy(password = "")
                        )
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------ validación

    private fun validarFormulario(f: FormularioFiscal): Map<String, String> = buildMap {
        if (f.razonSocial.trim().length !in 2..150) put("razonSocial", "La razón social debe tener entre 2 y 150 caracteres")
        if (f.formaJuridica.isBlank()) put("formaJuridica", "Elige el tipo de empresa")
        else {
            val opcion = FormaJuridicaOpcion.entries.find { it.codigo == f.formaJuridica }
            if (formaActual == null && opcion != null && !opcion.identificadorValido(nifEmpresa)) {
                put("formaJuridica", "El tipo de empresa no corresponde al NIF $nifEmpresa")
            }
        }
        if (f.direccion.isBlank()) put("direccion", "La dirección es obligatoria")
        if (!CODIGO_POSTAL.matches(f.codigoPostal)) put("codigoPostal", "Código postal no válido (5 cifras, de 01000 a 52999)")
        if (f.municipio.isBlank()) put("municipio", "Escribe el municipio y elígelo de la lista")
        if (f.provincia.isBlank()) put("provincia", "Escribe la provincia")

        val fecha = leerFecha(f.validoDesde)
        when {
            f.validoDesde.isBlank() -> put("validoDesde", "Indica desde qué fecha son válidos los datos")
            fecha == null -> put("validoDesde", "Fecha no válida (dd/mm/aaaa)")
            fechaUltima != null && !fecha.isAfter(fechaUltima) ->
                put("validoDesde", "Debe ser posterior al ${fechaUltima.format(FECHA)}, la del último cambio registrado")
            fecha.isAfter(LocalDate.now().plusDays(365)) -> put("validoDesde", "No puede ser de dentro de más de un año")
        }
        if (f.motivo.trim().length !in 5..255) put("motivo", "Indica el motivo del cambio (entre 5 y 255 caracteres)")

        if (isEmpty() && diferencias().isEmpty() && ultima != null) {
            put("razonSocial", "Los datos son iguales a los vigentes: no hay nada que cambiar")
        }
    }

    private fun domicilio(direccion: String?, cp: String?, municipio: String?, provincia: String?): String =
        listOfNotNull(direccion?.takeIf { it.isNotBlank() }, listOfNotNull(cp, municipio).joinToString(" ").takeIf { it.isNotBlank() },
            provincia?.takeIf { it.isNotBlank() }?.let { "($it)" }).joinToString(", ")

    companion object {
        private val FECHA: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
        private val CODIGO_POSTAL = Regex("^(0[1-9]|[1-4]\\d|5[0-2])\\d{3}$")

        /** Formas jurídicas a las que se puede pasar: autónomo solo a autónomo; S.L. y S.A. entre ellas. */
        fun formasPermitidas(actual: String?): List<FormaJuridicaOpcion> = when (actual) {
            "AUTONOMO" -> listOf(FormaJuridicaOpcion.AUTONOMO)
            "SL", "SA" -> listOf(FormaJuridicaOpcion.SL, FormaJuridicaOpcion.SA)
            else -> FormaJuridicaOpcion.entries.toList()
        }

        /** "AUTONOMO" -> "Autónomo/a". */
        fun etiquetaForma(codigo: String?): String =
            FormaJuridicaOpcion.entries.find { it.codigo == codigo }?.etiqueta ?: "Sin indicar"

        /** "01/01/2027" -> LocalDate (también 1/1/2027), o null si no es una fecha válida. */
        fun leerFecha(texto: String): LocalDate? {
            val partes = texto.trim().split('/', '-', '.')
            if (partes.size != 3) return null
            val numeros = partes.map { it.toIntOrNull() ?: return null }
            val (d, m, a) = numeros
            return runCatching { LocalDate.of(if (a < 100) a + 2000 else a, m, d) }.getOrNull()
        }
    }
}
