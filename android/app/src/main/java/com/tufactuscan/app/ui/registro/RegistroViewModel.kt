package com.tufactuscan.app.ui.registro

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tufactuscan.app.data.local.Municipio
import com.tufactuscan.app.data.local.Municipios
import com.tufactuscan.app.data.remote.dto.RegistroRequestDto
import com.tufactuscan.app.data.repositorio.AuthRepository
import com.tufactuscan.app.data.repositorio.ResultadoRegistro
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Todo lo que escribe el usuario en el formulario de registro.
 * Los nombres coinciden con los campos del JSON del servidor, así los errores
 * que devuelve («campos») se colocan en el campo correcto.
 */
data class FormularioRegistro(
    // 1. Responsable de la empresa
    val forma: FormaJuridicaOpcion? = null,
    val cargo: CargoOpcion? = null,
    val nombre: String = "",
    val apellidos: String = "",
    val email: String = "",
    val password: String = "",
    val passwordConfirmacion: String = "",
    // 2. Datos de la empresa
    val razonSocial: String = "",
    val nombreComercial: String = "",
    val nif: String = "",
    val emailEmpresa: String = "",
    val mismoCorreo: Boolean = false,
    val direccion: String = "",
    val codigoPostal: String = "",
    val municipio: String = "",
    val provincia: String = "",
    val municipioDeLaLista: Boolean = false,   // elegido de la lista: la provincia viene con él y no se edita
    val telefono: String = "",
    val aceptaPrivacidad: Boolean = false
)

/** Estado de la pantalla de registro. [errores]: nombre del campo -> mensaje en rojo. */
data class RegistroUiState(
    val formulario: FormularioRegistro = FormularioRegistro(),
    val errores: Map<String, String> = emptyMap(),
    val sugerencias: List<Municipio> = emptyList(),
    val enviando: Boolean = false,
    val errorGeneral: String? = null
)

/**
 * Lógica de la pantalla de registro de clientes (patrón MVVM).
 *
 * Uso: la pantalla llama a [editar] al escribir y a [registrar] al pulsar
 * «Crear cuenta». Antes de enviar se comprueban aquí las mismas reglas que el
 * servidor (así el usuario ve los errores al momento); el servidor las vuelve
 * a comprobar. Si el registro va bien, AuthRepository guarda la sesión y
 * MainActivity pasa sola a la lista de documentos.
 */
class RegistroViewModel(
    private val auth: AuthRepository,
    private val municipios: Municipios
) : ViewModel() {

    private val _estado = MutableStateFlow(RegistroUiState())
    val estado: StateFlow<RegistroUiState> = _estado.asStateFlow()

    private var busqueda: Job? = null

    /**
     * Cambia el formulario y borra el error de los campos que han cambiado.
     * Uso: viewModel.editar("nombre") { copy(nombre = texto) }
     */
    fun editar(vararg campos: String, cambio: FormularioRegistro.() -> FormularioRegistro) {
        _estado.update { it.copy(formulario = it.formulario.cambio(), errores = it.errores - campos.toSet(), errorGeneral = null) }
    }

    /** Al cambiar el tipo de empresa se borra el cargo (cada tipo tiene los suyos) y se revisa el identificador. */
    fun elegirForma(forma: FormaJuridicaOpcion) =
        editar("formaJuridica", "cargo", "nif") { copy(forma = forma, cargo = null) }

    /** El correo de acceso; si está marcada «Es el mismo correo de registro», también el de la empresa. */
    fun cambiarEmail(valor: String) =
        editar("email", "emailEmpresa") { copy(email = valor, emailEmpresa = if (mismoCorreo) valor else emailEmpresa) }

    fun cambiarMismoCorreo(marcado: Boolean) =
        editar("emailEmpresa") { copy(mismoCorreo = marcado, emailEmpresa = if (marcado) email else "") }

    /** Escribir en el municipio busca sugerencias en la lista del INE (tras una breve pausa). */
    fun cambiarMunicipio(texto: String) {
        editar("municipio", "provincia") { copy(municipio = texto, municipioDeLaLista = false, provincia = "") }
        busqueda?.cancel()
        busqueda = viewModelScope.launch {
            delay(150)
            val encontrados = municipios.buscar(texto)
            _estado.update { it.copy(sugerencias = encontrados) }
        }
    }

    /** Al tocar una sugerencia se rellenan el municipio y su provincia. */
    fun elegirMunicipio(m: Municipio) {
        busqueda?.cancel()
        editar("municipio", "provincia") { copy(municipio = m.nombre, provincia = m.provincia, municipioDeLaLista = true) }
        _estado.update { it.copy(sugerencias = emptyList()) }
    }

    /** Comprueba el identificador al salir del campo, para avisar sin esperar al final. */
    fun comprobarIdentificador() {
        val f = _estado.value.formulario
        val forma = f.forma ?: return
        if (f.nif.isNotBlank() && !forma.identificadorValido(normalizarNif(f.nif))) {
            _estado.update { it.copy(errores = it.errores + ("nif" to MENSAJE_IDENTIFICADOR)) }
        }
    }

    /** Valida y, si todo es correcto, envía el registro al servidor. */
    fun registrar() {
        if (_estado.value.enviando) return
        val errores = validar(_estado.value.formulario)
        if (errores.isNotEmpty()) {
            _estado.update { it.copy(errores = errores, errorGeneral = "Revisa los campos marcados en rojo") }
            return
        }
        val f = _estado.value.formulario
        _estado.update { it.copy(enviando = true, errorGeneral = null) }
        viewModelScope.launch {
            when (val r = auth.registrar(peticion(f))) {
                ResultadoRegistro.Ok -> _estado.update { it.copy(enviando = false) }   // MainActivity cambia de pantalla
                is ResultadoRegistro.Error -> _estado.update {
                    // Un correo ya registrado llega sin campo: se marca en el correo de acceso
                    val campos = if (r.campos.isEmpty() && r.mensaje.contains("correo")) mapOf("email" to r.mensaje) else r.campos
                    it.copy(enviando = false, errores = campos, errorGeneral = r.mensaje)
                }
            }
        }
    }

    // ------------------------------------------------------------ validación

    /** Las mismas reglas que RegistroRequest y AuthService en el servidor. */
    private fun validar(f: FormularioRegistro): Map<String, String> = buildMap {
        // 1. Responsable
        if (f.forma == null) put("formaJuridica", "Elige el tipo de empresa")
        if (f.cargo == null) put("cargo", "Elige tu cargo en la empresa")
        longitud("nombre", f.nombre, 2, 100, "El nombre")
        longitud("apellidos", f.apellidos, 2, 150, "Los apellidos")
        if (!EMAIL.matches(f.email.trim())) put("email", "Escribe un correo electrónico válido")
        if (f.password.length < 8 || !f.password.any { it.isLetter() } || !f.password.any { it.isDigit() }) {
            put("password", "Mínimo 8 caracteres, con al menos una letra y un número")
        }
        if (f.passwordConfirmacion != f.password) put("passwordConfirmacion", "Las contraseñas no coinciden")

        // 2. Empresa
        longitud("razonSocial", f.razonSocial, 2, 150, f.forma?.etiquetaRazonSocial ?: "La razón social")
        if (f.nombreComercial.length > 150) put("nombreComercial", "Máximo 150 caracteres")
        if (f.forma != null && !f.forma.identificadorValido(normalizarNif(f.nif))) put("nif", MENSAJE_IDENTIFICADOR)
        if (!EMAIL.matches(f.emailEmpresa.trim())) put("emailEmpresa", "Escribe un correo electrónico válido")
        longitud("direccion", f.direccion, 1, 255, "La dirección fiscal")
        if (!CODIGO_POSTAL.matches(f.codigoPostal)) put("codigoPostal", "5 cifras, de 01000 a 52999")
        if (f.municipio.isBlank()) put("municipio", "Escribe el municipio y elígelo de la lista")
        if (f.provincia.isBlank()) put("provincia", "Escribe la provincia")
        if (!TELEFONO.matches(f.telefono.replace(" ", ""))) put("telefono", "9 cifras (con +34 opcional)")
        if (!f.aceptaPrivacidad) put("aceptaPrivacidad", "Debes aceptar la política de privacidad")
    }

    private fun MutableMap<String, String>.longitud(campo: String, valor: String, min: Int, max: Int, nombre: String) {
        val v = valor.trim()
        when {
            v.isEmpty() -> put(campo, "$nombre: obligatorio")
            v.length < min -> put(campo, "Mínimo $min caracteres")
            v.length > max -> put(campo, "Máximo $max caracteres")
        }
    }

    /** Formulario -> cuerpo JSON del registro (forma y cargo ya validados). */
    private fun peticion(f: FormularioRegistro) = RegistroRequestDto(
        formaJuridica = requireNotNull(f.forma).codigo,
        cargo = requireNotNull(f.cargo).codigo,
        nombre = f.nombre.trim(),
        apellidos = f.apellidos.trim(),
        email = f.email.trim().lowercase(),
        password = f.password,
        passwordConfirmacion = f.passwordConfirmacion,
        razonSocial = f.razonSocial.trim(),
        nombreComercial = f.nombreComercial.trim().ifEmpty { null },
        nif = normalizarNif(f.nif),
        emailEmpresa = f.emailEmpresa.trim().lowercase(),
        direccion = f.direccion.trim(),
        codigoPostal = f.codigoPostal,
        municipio = f.municipio.trim(),
        provincia = f.provincia.trim(),
        telefono = f.telefono.replace(" ", ""),
        aceptaPrivacidad = f.aceptaPrivacidad
    )

    companion object {
        const val MENSAJE_IDENTIFICADOR = "Introduzca un número de identificador válido"

        private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        private val CODIGO_POSTAL = Regex("^(0[1-9]|[1-4]\\d|5[0-2])\\d{3}$")
        private val TELEFONO = Regex("^(\\+34)?[6789]\\d{8}$")

        /** " b-12.345.674 " -> "B12345674". */
        fun normalizarNif(nif: String): String = nif.uppercase().replace(Regex("[^A-Z0-9]"), "")
    }
}
