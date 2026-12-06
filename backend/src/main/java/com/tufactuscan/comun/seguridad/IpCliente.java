package com.tufactuscan.comun.seguridad;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Obtiene la dirección IP de quien hace la petición.
 *
 * <p>Uso: {@code IpCliente.de(peticion, confiarProxy)} o, desde un servicio,
 * {@code IpCliente.actual(confiarProxy)}. La usan el límite de peticiones y
 * el registro de seguridad.</p>
 *
 * <p>Detrás de un proxy de confianza (ngrok) todas las conexiones llegan desde
 * el propio proxy, así que la IP real viene en la cabecera
 * {@code X-Forwarded-For} (la primera de la lista). Esa cabecera solo se usa
 * si {@code confiarProxy} es {@code true}: si no, cualquiera podría
 * inventársela para hacerse pasar por otra IP.</p>
 */
public final class IpCliente {

    private IpCliente() {
    }

    /** IP del cliente de la petición indicada. */
    public static String de(HttpServletRequest peticion, boolean confiarProxy) {
        if (confiarProxy) {
            String reenviada = peticion.getHeader("X-Forwarded-For");
            if (reenviada != null && !reenviada.isBlank()) {
                return reenviada.split(",")[0].trim();
            }
        }
        return peticion.getRemoteAddr();
    }

    /** IP del cliente de la petición en curso, o "-" si no hay petición (p. ej. al arrancar). */
    public static String actual(boolean confiarProxy) {
        HttpServletRequest peticion = peticionActual();
        return peticion == null ? "-" : de(peticion, confiarProxy);
    }

    /** Petición HTTP en curso, o null si el código no se ejecuta dentro de una petición. */
    static HttpServletRequest peticionActual() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes atributos) {
            return atributos.getRequest();
        }
        return null;
    }
}
