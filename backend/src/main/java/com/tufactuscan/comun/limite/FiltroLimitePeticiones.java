package com.tufactuscan.comun.limite;

import com.tufactuscan.comun.seguridad.IpCliente;
import com.tufactuscan.comun.seguridad.RegistroSeguridad;
import com.tufactuscan.comun.seguridad.RespuestasSeguridad;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Filtro que limita el número de peticiones por minuto para evitar abusos
 * (fuerza bruta en el login, cargas masivas, scripts en bucle).
 *
 * <p>Uso: {@code SeguridadConfig} lo coloca justo después de validar el token,
 * así ya se sabe qué usuario hace la petición. Clasifica cada petición en uno
 * de tres tipos, cada uno con su propio límite:</p>
 * <ul>
 *   <li><b>Pública</b> (login y registro): por dirección IP, porque aún no hay usuario.</li>
 *   <li><b>Subida</b> (sincronización y ficheros): por usuario.</li>
 *   <li><b>General</b> (resto de {@code /api}): por usuario, o por IP si no hay sesión.</li>
 * </ul>
 * <p>Si se supera el límite responde <b>429 Too Many Requests</b> con la
 * cabecera {@code Retry-After} (segundos que hay que esperar) y lo anota en
 * el registro de seguridad.</p>
 *
 * <p>No es un {@code @Component} a propósito: si lo fuera, Spring Boot lo
 * registraría también como filtro normal y contaría cada petición dos veces.</p>
 */
public class FiltroLimitePeticiones extends OncePerRequestFilter {

    private final LimitePeticionesProperties limites;
    private final LimitadorPeticiones limitador;
    private final RespuestasSeguridad respuestas;
    private final RegistroSeguridad registro;

    public FiltroLimitePeticiones(LimitePeticionesProperties limites,
                                  LimitadorPeticiones limitador,
                                  RespuestasSeguridad respuestas,
                                  RegistroSeguridad registro) {
        this.limites = limites;
        this.limitador = limitador;
        this.respuestas = respuestas;
        this.registro = registro;
    }

    /** Solo se limita la API; Swagger y el resto no pasan por aquí. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest peticion) {
        return !limites.activo() || !peticion.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse respuesta,
                                    FilterChain cadena) throws ServletException, IOException {
        Tipo tipo = clasificar(peticion);
        String clave = tipo.name().toLowerCase() + ":" + quien(peticion);

        LimitadorPeticiones.Resultado resultado = limitador.consumir(clave, limitePara(tipo));
        if (!resultado.permitido()) {
            registro.limiteSuperado(clave);
            respuestas.demasiadasPeticiones(respuesta, resultado.esperaSegundos());
            return;
        }
        cadena.doFilter(peticion, respuesta);
    }

    /** Tipos de petición, cada uno con su límite. */
    enum Tipo { PUBLICA, SUBIDA, GENERAL }

    /** Decide el tipo de petición según el método y la ruta. */
    static Tipo clasificar(HttpServletRequest peticion) {
        String ruta = peticion.getRequestURI();
        boolean post = "POST".equalsIgnoreCase(peticion.getMethod());

        if (post && (ruta.equals("/api/auth/login") || ruta.equals("/api/auth/registro"))) {
            return Tipo.PUBLICA;
        }
        if (post && (ruta.equals("/api/sync/subir")
                || ruta.matches("/api/documentos/[^/]+/ficheros"))) {
            return Tipo.SUBIDA;
        }
        return Tipo.GENERAL;
    }

    private int limitePara(Tipo tipo) {
        return switch (tipo) {
            case PUBLICA -> limites.publicasPorMinuto();
            case SUBIDA -> limites.subidasPorMinuto();
            case GENERAL -> limites.generalPorMinuto();
        };
    }

    /**
     * Identifica a quien hace la petición: el id de usuario del token si hay
     * sesión, o la dirección IP si no la hay (login, registro).
     */
    private String quien(HttpServletRequest peticion) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt) {
            return "u:" + jwt.getToken().getSubject();
        }
        return "ip:" + IpCliente.de(peticion, limites.confiarProxy());
    }
}
