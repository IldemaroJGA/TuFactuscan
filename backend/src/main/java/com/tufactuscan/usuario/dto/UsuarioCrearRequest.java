package com.tufactuscan.usuario.dto;

import com.tufactuscan.usuario.Rol;
import jakarta.validation.constraints.*;

/**
 * Datos para dar de alta un usuario en la empresa (solo ADMIN).
 *
 * <p>Uso: cuerpo de {@code POST /api/usuarios}. La contraseña inicial debe
 * tener al menos 8 caracteres, con una letra y un número; el usuario podrá
 * cambiarla después.</p>
 */
public record UsuarioCrearRequest(

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 100)
        String nombre,

        /** Opcional para los empleados (en el registro del ADMIN es obligatorio). */
        @Size(max = 150, message = "Los apellidos no pueden superar los 150 caracteres")
        String apellidos,

        @NotBlank(message = "El email es obligatorio")
        @Email(message = "No es un email válido")
        @Size(max = 150)
        String email,

        @NotBlank(message = "La contraseña es obligatoria")
        @Size(min = 8, max = 100, message = "La contraseña debe tener entre 8 y 100 caracteres")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "La contraseña debe tener al menos una letra y un número")
        String password,

        @NotNull(message = "El rol es obligatorio (ADMIN o EMPLEADO)")
        Rol rol) {
}
