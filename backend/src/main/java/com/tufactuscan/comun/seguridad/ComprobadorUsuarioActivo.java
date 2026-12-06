package com.tufactuscan.comun.seguridad;

import com.tufactuscan.usuario.UsuarioRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Comprueba si un usuario sigue activo, con una memoria (caché) corta para
 * no consultar MySQL en cada petición.
 *
 * <p>Uso: {@link FiltroUsuarioActivo} llama a {@code estaActivo(id)} en cada
 * petición con token. Cuando un administrador activa o desactiva a alguien,
 * {@code UsuarioService} llama a {@code olvidar(id)} y el cambio se aplica
 * en la siguiente petición. La caducidad (30 s por defecto) solo importa si
 * la base de datos se cambia a mano.</p>
 */
@Component
public class ComprobadorUsuarioActivo {

    private final UsuarioRepository usuarios;
    private final long duracionNanos;
    private final Map<Long, Entrada> memoria = new ConcurrentHashMap<>();

    /** Lo que se recuerda de cada usuario y hasta cuándo. */
    private record Entrada(boolean activo, long caducaEn) {
    }

    public ComprobadorUsuarioActivo(UsuarioRepository usuarios,
                                    @Value("${tufactuscan.seguridad.cache-activo-segundos:30}") long segundos) {
        this.usuarios = usuarios;
        this.duracionNanos = segundos * 1_000_000_000L;
    }

    /**
     * Indica si el usuario existe y está activo.
     *
     * @param usuarioId id del usuario (el "subject" del token)
     */
    public boolean estaActivo(Long usuarioId) {
        long ahora = System.nanoTime();
        Entrada entrada = memoria.get(usuarioId);
        if (entrada != null && ahora - entrada.caducaEn() < 0) {
            return entrada.activo();
        }
        // Un usuario que ya no existe cuenta como no activo
        boolean activo = usuarios.findActivoById(usuarioId).orElse(false);
        memoria.put(usuarioId, new Entrada(activo, ahora + duracionNanos));
        return activo;
    }

    /** Olvida lo recordado de un usuario, para que el próximo acceso consulte la base de datos. */
    public void olvidar(Long usuarioId) {
        memoria.remove(usuarioId);
    }
}
