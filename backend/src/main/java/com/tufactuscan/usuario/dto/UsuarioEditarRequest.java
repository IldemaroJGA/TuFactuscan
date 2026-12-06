package com.tufactuscan.usuario.dto;

import com.tufactuscan.usuario.Rol;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Datos para editar un usuario (solo ADMIN).
 *
 * <p>Uso: cuerpo de {@code PUT /api/usuarios/{id}}. El email no se cambia
 * aquí porque es el identificador de acceso.</p>
 */
public record UsuarioEditarRequest(

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 100)
        String nombre,

        /** Opcional para los empleados (en el registro del ADMIN es obligatorio). */
        @Size(max = 150, message = "Los apellidos no pueden superar los 150 caracteres")
        String apellidos,

        @NotNull(message = "El rol es obligatorio (ADMIN o EMPLEADO)")
        Rol rol,

        @NotNull(message = "Indica si el usuario está activo")
        Boolean activo) {
}
