package com.tufactuscan.comun.seguridad;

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
 * Corta al momento a un usuario desactivado aunque su token siga sin caducar.
 *
 * <p>Por qué hace falta: el token JWT dura 8 horas y el estado "activo" solo
 * se miraba al iniciar sesión. Sin este filtro, un usuario desactivado podría
 * seguir usando la API hasta que caducara su token.</p>
 *
 * <p>Uso: {@code SeguridadConfig} lo coloca justo después de validar el token.
 * Si el usuario no está activo responde 401 {@code USUARIO_DESACTIVADO}, lo
 * anota en el registro de seguridad y la app vuelve al login.</p>
 *
 * <p>No es un {@code @Component} a propósito, para que Spring Boot no lo
 * registre dos veces.</p>
 */
public class FiltroUsuarioActivo extends OncePerRequestFilter {

    private final ComprobadorUsuarioActivo comprobador;
    private final RespuestasSeguridad respuestas;
    private final RegistroSeguridad registro;

    public FiltroUsuarioActivo(ComprobadorUsuarioActivo comprobador,
                               RespuestasSeguridad respuestas,
                               RegistroSeguridad registro) {
        this.comprobador = comprobador;
        this.respuestas = respuestas;
        this.registro = registro;
    }

    /** Solo se comprueba la API. */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest peticion) {
        return !peticion.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest peticion, HttpServletResponse respuesta,
                                    FilterChain cadena) throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwt) {
            Long usuarioId = Long.valueOf(jwt.getToken().getSubject());
            if (!comprobador.estaActivo(usuarioId)) {
                registro.accesoUsuarioDesactivado(usuarioId);
                SecurityContextHolder.clearContext();
                respuestas.usuarioDesactivado(respuesta);
                return;
            }
        }
        cadena.doFilter(peticion, respuesta);
    }
}
