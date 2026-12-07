package com.tufactuscan.empresa.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Datos de contacto de la empresa, que el administrador cambia directamente.
 *
 * <p>Uso: cuerpo de {@code PUT /api/empresa/contacto}. No afectan a la
 * comprobación de las facturas, por eso no necesitan el trámite protegido.</p>
 *
 * <pre>{ "nombreComercial": "Taller Gotera", "email": "facturas@tallergotera.es", "telefono": "910000000" }</pre>
 */
public record ContactoRequest(

        @Size(max = 150, message = "El nombre comercial no puede superar los 150 caracteres")
        String nombreComercial,

        @NotBlank(message = "El correo de la empresa es obligatorio")
        @Email(message = "No es un correo electrónico válido")
        @Size(max = 150)
        String email,

        @NotBlank(message = "El teléfono es obligatorio")
        @Pattern(regexp = "^(\\+34)?[6789]\\d{8}$", message = "Teléfono no válido (9 cifras, con +34 opcional)")
        String telefono) {
}
