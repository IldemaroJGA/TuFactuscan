package com.tufactuscan.comun.seguridad;

import com.tufactuscan.comun.limite.LimitePeticionesProperties;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Registro de seguridad: anota los sucesos importantes en {@code logs/seguridad.log}
 * (fichero aparte, uno por día, se guardan 30 días; ver {@code logback-spring.xml}).
 *
 * <p>Uso: inyectarlo y llamar al método del suceso, por ejemplo
 * {@code registro.loginFallido(email)}. La IP y la ruta se toman solas de la
 * petición en curso. Cada línea tiene el formato:</p>
 * <pre>2026-12-07 10:15:02 | LOGIN_FALLIDO        | email=ana@empresa.es | ip=83.45.12.7</pre>
 *
 * <p>Sirve para detectar abusos (fuerza bruta, cargas masivas, accesos sin
 * permiso) y como evidencia de quién hizo qué. Contiene datos personales
 * (correo e IP): por eso no se sube a Git y solo se conserva 30 días (RGPD).</p>
 */
@Component
public class RegistroSeguridad {

    /** Logger con nombre propio: logback lo envía al fichero seguridad.log. */
    private static final Logger log = LoggerFactory.getLogger("SEGURIDAD");

    private final boolean confiarProxy;

    public RegistroSeguridad(LimitePeticionesProperties limites) {
        this.confiarProxy = limites.confiarProxy();
    }

    /** Inicio de sesión correcto. */
    public void loginCorrecto(Long usuarioId, String email) {
        escribir("LOGIN_CORRECTO", "usuario=" + usuarioId + " | email=" + email);
    }

    /** Inicio de sesión fallido (email inexistente, contraseña mala o usuario desactivado). */
    public void loginFallido(String email) {
        escribir("LOGIN_FALLIDO", "email=" + email);
    }

    /** Alta de un cliente nuevo (empresa + su primer administrador). */
    public void altaEmpresa(Long empresaId, Long usuarioId, String email) {
        escribir("ALTA_EMPRESA", "empresa=" + empresaId + " | usuario=" + usuarioId + " | email=" + email);
    }

    /** Se ha superado el límite de peticiones (respuesta 429). */
    public void limiteSuperado(String clave) {
        escribir("LIMITE_SUPERADO", clave + " | " + rutaActual());
    }

    /** Un usuario ha intentado una acción que su rol no permite (respuesta 403). */
    public void accesoDenegado() {
        escribir("ACCESO_DENEGADO", quien() + " | " + rutaActual());
    }

    /** Un usuario desactivado ha intentado usar su token (respuesta 401). */
    public void accesoUsuarioDesactivado(Long usuarioId) {
        escribir("ACCESO_DESACTIVADO", "usuario=" + usuarioId + " | " + rutaActual());
    }

    /** Un administrador ha activado o desactivado a un usuario. */
    public void cambioActivo(Long usuarioId, boolean activo) {
        escribir(activo ? "USUARIO_ACTIVADO" : "USUARIO_DESACTIVADO", quien() + " | usuario=" + usuarioId);
    }

    /** Un administrador ha cambiado el rol de un usuario. */
    public void cambioRol(Long usuarioId, String rolNuevo) {
        escribir("CAMBIO_ROL", quien() + " | usuario=" + usuarioId + " | rol=" + rolNuevo);
    }

    /** Un usuario ha cambiado su propia contraseña. */
    public void cambioPassword(Long usuarioId) {
        escribir("CAMBIO_PASSWORD", "usuario=" + usuarioId);
    }

    /** Un administrador ha cambiado los datos de contacto de la empresa. */
    public void cambioContactoEmpresa(Long empresaId) {
        escribir("CAMBIO_CONTACTO", quien() + " | empresa=" + empresaId);
    }

    /** Un administrador ha registrado un cambio de datos fiscales (versión nueva del historial). */
    public void cambioDatosFiscales(Long empresaId, Long versionId, java.time.LocalDate validoDesde) {
        escribir("CAMBIO_FISCAL", quien() + " | empresa=" + empresaId + " | version=" + versionId
                + " | desde=" + validoDesde);
    }

    /** Intento de cambio de datos fiscales con la contraseña incorrecta. */
    public void cambioFiscalRechazado(Long empresaId) {
        escribir("CAMBIO_FISCAL_FALLO", quien() + " | empresa=" + empresaId);
    }

    // ------------------------------------------------------------------

    /** Escribe una línea: suceso alineado, detalle e IP. */
    private void escribir(String suceso, String detalle) {
        log.info("{} | {} | ip={}", String.format("%-20s", suceso), limpiar(detalle), IpCliente.actual(confiarProxy));
    }

    /** Usuario de la petición en curso ("admin=1" si hay sesión) o "anonimo". */
    private static String quien() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt) {
            return "por=" + jwt.getToken().getSubject();
        }
        return "por=anonimo";
    }

    /** Método y ruta de la petición en curso, p. ej. "DELETE /api/usuarios/7". */
    private static String rutaActual() {
        HttpServletRequest peticion = IpCliente.peticionActual();
        return peticion == null ? "-" : peticion.getMethod() + " " + peticion.getRequestURI();
    }

    /**
     * Evita que un texto escrito por el usuario (p. ej. el email del login)
     * meta saltos de línea falsos en el registro ("log injection") y limita
     * su longitud.
     */
    private static String limpiar(String texto) {
        String limpio = texto.replaceAll("[\\r\\n\\t]", "_");
        return limpio.length() > 300 ? limpio.substring(0, 300) + "..." : limpio;
    }
}
