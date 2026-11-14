package com.tufactuscan.usuario.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Datos para que un usuario cambie su propia contraseña.
 *
 * <p>Uso: cuerpo de {@code PUT /api/usuarios/me/password}. Se pide la
 * contraseña actual para que nadie pueda cambiarla con una sesión ajena abierta.</p>
 */
public record CambioPasswordRequest(

        @NotBlank(message = "La contraseña actual es obligatoria")
        String passwordActual,

        @NotBlank(message = "La contraseña nueva es obligatoria")
        @Size(min = 8, max = 100, message = "La contraseña debe tener entre 8 y 100 caracteres")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "La contraseña debe tener al menos una letra y un número")
        String passwordNueva) {
}
