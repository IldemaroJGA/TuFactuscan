package com.tufactuscan.usuario;

import com.tufactuscan.comun.error.ConflictoException;
import com.tufactuscan.comun.error.NoEncontradoException;
import com.tufactuscan.comun.seguridad.ComprobadorUsuarioActivo;
import com.tufactuscan.comun.seguridad.RegistroSeguridad;
import com.tufactuscan.comun.seguridad.UsuarioActual;
import com.tufactuscan.empresa.EmpresaRepository;
import com.tufactuscan.usuario.dto.CambioPasswordRequest;
import com.tufactuscan.usuario.dto.UsuarioCrearRequest;
import com.tufactuscan.usuario.dto.UsuarioEditarRequest;
import com.tufactuscan.usuario.dto.UsuarioResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;

/**
 * Lógica de gestión de usuarios de la empresa.
 *
 * <p>Uso: lo llama {@link UsuarioController}. Alta, edición y desactivación
 * son del ADMIN y siempre dentro de su empresa. Cambiar la contraseña propia
 * lo puede hacer cualquiera. Para que una empresa nunca se quede sin
 * administrador, un ADMIN no puede quitarse a sí mismo el rol ni desactivarse.</p>
 *
 * <p>Seguridad: al activar o desactivar a alguien se avisa a
 * {@link ComprobadorUsuarioActivo} para que el corte sea inmediato, y los
 * cambios de estado, rol y contraseña quedan en el registro de seguridad.</p>
 */
@Service
public class UsuarioService {

    private final UsuarioRepository usuarios;
    private final EmpresaRepository empresas;
    private final PasswordEncoder passwordEncoder;
    private final ComprobadorUsuarioActivo comprobadorActivo;
    private final RegistroSeguridad registro;

    public UsuarioService(UsuarioRepository usuarios, EmpresaRepository empresas, PasswordEncoder passwordEncoder,
                          ComprobadorUsuarioActivo comprobadorActivo, RegistroSeguridad registro) {
        this.usuarios = usuarios;
        this.empresas = empresas;
        this.passwordEncoder = passwordEncoder;
        this.comprobadorActivo = comprobadorActivo;
        this.registro = registro;
    }

    /** Usuarios de la empresa del usuario autenticado (nunca de otra empresa). */
    @Transactional(readOnly = true)
    public List<UsuarioResponse> listarDeMiEmpresa() {
        Long empresaId = UsuarioActual.obtener().empresaId();
        return usuarios.findByEmpresaIdOrderByNombreAsc(empresaId).stream()
                .map(UsuarioResponse::desde)
                .toList();
    }

    /**
     * Da de alta un usuario en la empresa del ADMIN.
     *
     * @throws ConflictoException si el email ya está registrado
     */
    @Transactional
    public UsuarioResponse crear(UsuarioCrearRequest datos) {
        Long empresaId = UsuarioActual.obtener().empresaId();
        String email = datos.email().trim().toLowerCase(Locale.ROOT);
        if (usuarios.existsByEmail(email)) {
            throw new ConflictoException("Ya existe un usuario con el email " + email);
        }
        Usuario usuario = new Usuario(empresas.getReferenceById(empresaId), datos.nombre().trim(), email,
                passwordEncoder.encode(datos.password()), datos.rol());
        usuario.setApellidos(textoOpcional(datos.apellidos()));
        return UsuarioResponse.desde(usuarios.save(usuario));
    }

    /** Edita nombre, apellidos, rol y estado activo de un usuario de la empresa. */
    @Transactional
    public UsuarioResponse actualizar(Long id, UsuarioEditarRequest datos) {
        UsuarioActual actual = UsuarioActual.obtener();
        Usuario usuario = buscar(id, actual.empresaId());

        boolean esUnoMismo = usuario.getId().equals(actual.id());
        if (esUnoMismo && (datos.rol() != Rol.ADMIN || !datos.activo())) {
            throw new ConflictoException("No puedes quitarte el rol de administrador ni desactivarte a ti mismo");
        }
        if (usuario.getRol() != datos.rol()) {
            registro.cambioRol(usuario.getId(), datos.rol().name());
        }
        if (usuario.isActivo() != datos.activo()) {
            registro.cambioActivo(usuario.getId(), datos.activo());
            comprobadorActivo.olvidar(usuario.getId());   // el corte o la vuelta es inmediata
        }
        usuario.setNombre(datos.nombre().trim());
        usuario.setApellidos(textoOpcional(datos.apellidos()));
        usuario.setRol(datos.rol());
        usuario.setActivo(datos.activo());
        return UsuarioResponse.desde(usuario);
    }

    /** Desactiva un usuario (no se borra, para conservar quién escaneó cada documento). */
    @Transactional
    public void desactivar(Long id) {
        UsuarioActual actual = UsuarioActual.obtener();
        Usuario usuario = buscar(id, actual.empresaId());
        if (usuario.getId().equals(actual.id())) {
            throw new ConflictoException("No puedes desactivarte a ti mismo");
        }
        usuario.setActivo(false);
        registro.cambioActivo(usuario.getId(), false);
        comprobadorActivo.olvidar(usuario.getId());   // deja de poder usar su token al momento
    }

    /**
     * Cambia la contraseña del propio usuario tras comprobar la actual.
     *
     * @throws ConflictoException si la contraseña actual no es correcta
     */
    @Transactional
    public void cambiarMiPassword(CambioPasswordRequest datos) {
        UsuarioActual actual = UsuarioActual.obtener();
        Usuario usuario = buscar(actual.id(), actual.empresaId());
        if (!passwordEncoder.matches(datos.passwordActual(), usuario.getPasswordHash())) {
            throw new ConflictoException("La contraseña actual no es correcta");
        }
        usuario.setPasswordHash(passwordEncoder.encode(datos.passwordNueva()));
        registro.cambioPassword(usuario.getId());
    }

    /** Texto opcional: null si viene vacío, o sin espacios a los lados. */
    private static String textoOpcional(String texto) {
        return (texto == null || texto.isBlank()) ? null : texto.trim();
    }

    /** Busca un usuario de la empresa o lanza 404 (también si es de otra empresa). */
    private Usuario buscar(Long id, Long empresaId) {
        return usuarios.findById(id)
                .filter(u -> u.getEmpresa().getId().equals(empresaId))
                .orElseThrow(() -> new NoEncontradoException("Usuario no encontrado"));
    }
}
