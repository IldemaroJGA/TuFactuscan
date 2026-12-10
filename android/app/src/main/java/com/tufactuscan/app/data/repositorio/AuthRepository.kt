package com.tufactuscan.app.data.repositorio

import com.tufactuscan.app.data.remote.TuFactuScanApi
import com.tufactuscan.app.data.remote.dto.LoginRequestDto
import com.tufactuscan.app.data.remote.dto.LoginResponseDto
import com.tufactuscan.app.data.remote.dto.RegistroRequestDto
import com.tufactuscan.app.data.remote.errorDeApi
import com.tufactuscan.app.data.remote.mensajeDeError
import com.tufactuscan.app.data.sesion.Sesion
import com.tufactuscan.app.data.sesion.SesionRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import retrofit2.HttpException

/**
 * Resultado del registro: Ok, o Error con el mensaje general y, si el servidor
 * los indica, los errores de cada campo (clave = nombre del campo del JSON, p. ej. "nif").
 */
sealed interface ResultadoRegistro {
    data object Ok : ResultadoRegistro
    data class Error(val mensaje: String, val campos: Map<String, String> = emptyMap()) : ResultadoRegistro
}

/**
 * Inicio y cierre de sesión.
 *
 * Uso: lo llaman LoginViewModel y RegistroViewModel. Si el login o el
 * registro son correctos, guarda la sesión;
 * a partir de ese momento el interceptor añade el token a cada petición.
 *
 * Copia local y privacidad:
 * - Al iniciar sesión, si la copia del móvil era de otro usuario se borra.
 * - [cerrarSesion] (el usuario pulsa «Salir») borra la copia local.
 * - [sesionCaducada] (el token ha caducado o el usuario se ha desactivado)
 *   solo quita el token: si el mismo usuario vuelve a entrar, recupera sus
 *   documentos pendientes de enviar en lugar de perderlos.
 */
class AuthRepository(
    private val api: TuFactuScanApi,
    private val sesiones: SesionRepository,
    private val documentos: DocumentoRepository
) {

    /** Comprueba las credenciales en el servidor y guarda la sesión si son correctas. */
    suspend fun iniciarSesion(email: String, password: String): Resultado<Sesion> = try {
        Resultado.Ok(abrirSesion(api.login(LoginRequestDto(email.trim(), password))))
    } catch (e: Exception) {
        Resultado.Error(mensajeDeError(e))
    }

    /**
     * Registra un cliente nuevo (empresa + responsable). Si va bien, el
     * servidor devuelve la sesión igual que el login y se entra directamente.
     */
    suspend fun registrar(datos: RegistroRequestDto): ResultadoRegistro = try {
        abrirSesion(api.registro(datos))
        ResultadoRegistro.Ok
    } catch (e: HttpException) {
        val error = errorDeApi(e)
        ResultadoRegistro.Error(error?.mensaje ?: "Error del servidor (${e.code()})", error?.campos.orEmpty())
    } catch (e: Exception) {
        ResultadoRegistro.Error(mensajeDeError(e))
    }

    /** Guarda la sesión devuelta por el login o el registro (con los datos de la empresa). */
    private suspend fun abrirSesion(respuesta: LoginResponseDto): Sesion {
        val u = respuesta.usuario
        val sesion = Sesion(
            token = respuesta.token,
            nombre = u.nombre,
            email = u.email,
            rol = u.rol,
            empresaNombre = u.empresaNombre,
            empresaNif = u.empresaNif.orEmpty(),
            empresaCodigoPostal = u.empresaCodigoPostal.orEmpty(),
            empresaMunicipio = u.empresaMunicipio.orEmpty()
        )
        documentos.prepararCopiaPara(sesion.email)
        sesiones.guardar(sesion)
        descargarHistorialFiscal(sesion.token)
        return sesion
    }

    /**
     * Descarga el historial fiscal de la empresa y lo guarda en la sesión, para
     * comprobar cada factura con el domicilio vigente en su fecha (también sin
     * conexión). Si falla, no pasa nada: se usan los datos vigentes de la sesión.
     */
    private suspend fun descargarHistorialFiscal(token: String) {
        // El interceptor lee el token de la sesión guardada: se espera a que esté disponible
        withTimeoutOrNull(5_000) { sesiones.sesion.first { it?.token == token } } ?: return
        runCatching { api.historialFiscal() }
            .onSuccess { lista -> sesiones.actualizarHistorial(lista.map { it.aVersionFiscal() }) }
    }

    /** Número de documentos guardados en el móvil que aún no se han enviado (para avisar antes de salir). */
    suspend fun documentosSinEnviar(): Int = documentos.contarSinEnviar()

    /** El usuario cierra sesión: se borra la sesión y la copia local del móvil. */
    suspend fun cerrarSesion() {
        documentos.borrarCopiaLocal()
        sesiones.cerrar()
    }

    /** El servidor ha rechazado el token (401): se vuelve al login conservando la copia local. */
    suspend fun sesionCaducada() = sesiones.cerrar()
}
