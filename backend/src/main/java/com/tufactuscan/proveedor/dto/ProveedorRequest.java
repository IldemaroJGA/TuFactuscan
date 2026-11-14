package com.tufactuscan.proveedor.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Datos para crear o editar un proveedor.
 *
 * <p>Uso: cuerpo JSON de {@code POST /api/proveedores} y
 * {@code PUT /api/proveedores/{id}}. Solo el nombre es obligatorio; el NIF,
 * si se envía, debe tener formato de NIF/CIF/NIE español (8 dígitos + letra,
 * o letra + 7 dígitos + dígito/letra).</p>
 */
public record ProveedorRequest(

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 150)
        String nombre,

        @Pattern(regexp = "^([0-9]{8}[A-Z]|[A-Z][0-9]{7}[0-9A-Z])$",
                message = "El NIF/CIF no tiene un formato válido")
        String nif,

        @Email(message = "No es un email válido")
        @Size(max = 150)
        String email,

        @Size(max = 20)
        String telefono,

        @Size(max = 255)
        String direccion) {
}
