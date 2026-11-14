package com.tufactuscan.usuario;

import com.tufactuscan.usuario.dto.CambioPasswordRequest;
import com.tufactuscan.usuario.dto.UsuarioCrearRequest;
import com.tufactuscan.usuario.dto.UsuarioEditarRequest;
import com.tufactuscan.usuario.dto.UsuarioResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Endpoints de gestión de usuarios ({@code /api/usuarios}).
 *
 * <p>Uso: {@code @PreAuthorize("hasRole('ADMIN')")} en la clase protege todos
 * los métodos; un EMPLEADO recibe 403. La excepción es el cambio de
 * contraseña propia, que redefine su propia regla ({@code isAuthenticated()}).</p>
 */
@RestController
@RequestMapping("/api/usuarios")
@PreAuthorize("hasRole('ADMIN')")
public class UsuarioController {

    private final UsuarioService usuarioService;

    public UsuarioController(UsuarioService usuarioService) {
        this.usuarioService = usuarioService;
    }

    /** GET /api/usuarios: lista los usuarios de la empresa. */
    @GetMapping
    public List<UsuarioResponse> listar() {
        return usuarioService.listarDeMiEmpresa();
    }

    /** POST /api/usuarios: da de alta un usuario (201 Created). */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse crear(@Valid @RequestBody UsuarioCrearRequest datos) {
        return usuarioService.crear(datos);
    }

    /** PUT /api/usuarios/{id}: edita nombre, rol y estado activo. */
    @PutMapping("/{id}")
    public UsuarioResponse actualizar(@PathVariable Long id, @Valid @RequestBody UsuarioEditarRequest datos) {
        return usuarioService.actualizar(id, datos);
    }

    /** DELETE /api/usuarios/{id}: desactiva el usuario (204 No Content). */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desactivar(@PathVariable Long id) {
        usuarioService.desactivar(id);
    }

    /** PUT /api/usuarios/me/password: cambia la contraseña propia. Cualquier usuario autenticado. */
    @PutMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("isAuthenticated()")
    public void cambiarMiPassword(@Valid @RequestBody CambioPasswordRequest datos) {
        usuarioService.cambiarMiPassword(datos);
    }
}
