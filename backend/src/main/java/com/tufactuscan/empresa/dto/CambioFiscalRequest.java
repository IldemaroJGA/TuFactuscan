package com.tufactuscan.empresa.dto;

import com.tufactuscan.empresa.FormaJuridica;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Cambio de los datos fiscales de la empresa (trámite protegido).
 *
 * <p>Uso: cuerpo de {@code POST /api/empresa/datos-fiscales}. Crea una versión
 * nueva del historial. Para evitar cambios por error o sin motivo exige:
 * motivo, fecha desde la que vale, la contraseña del administrador y que
 * confirme que ha comprobado los datos con la escritura o el censo de Hacienda.
 * Las reglas que dependen de los datos guardados (fecha posterior a la última
 * versión, forma jurídica compatible, contraseña correcta) las comprueba
 * EmpresaService.</p>
 *
 * <pre>
 * {
 *   "razonSocial": "Taller Mecánico Gotera S.L.", "formaJuridica": "SL",
 *   "direccion": "Av. de la Industria 5", "codigoPostal": "28108",
 *   "municipio": "Alcobendas", "provincia": "Madrid",
 *   "validoDesde": "2027-01-01", "motivo": "Traslado del taller a nueva nave",
 *   "password": "Admin1234!", "confirmaDocumentacion": true
 * }
 * </pre>
 */
public record CambioFiscalRequest(

        @NotBlank(message = "La razón social es obligatoria")
        @Size(min = 2, max = 150, message = "La razón social debe tener entre 2 y 150 caracteres")
        String razonSocial,

        @NotNull(message = "Elige el tipo de empresa")
        FormaJuridica formaJuridica,

        @NotBlank(message = "La dirección es obligatoria")
        @Size(max = 255, message = "La dirección no puede superar los 255 caracteres")
        String direccion,

        @NotBlank(message = "El código postal es obligatorio")
        @Pattern(regexp = "^(0[1-9]|[1-4]\\d|5[0-2])\\d{3}$", message = "Código postal no válido (5 cifras, de 01000 a 52999)")
        String codigoPostal,

        @NotBlank(message = "El municipio es obligatorio")
        @Size(max = 100)
        String municipio,

        @NotBlank(message = "La provincia es obligatoria")
        @Size(max = 100)
        String provincia,

        @NotNull(message = "Indica desde qué fecha son válidos los datos")
        LocalDate validoDesde,

        @NotBlank(message = "Indica el motivo del cambio")
        @Size(min = 5, max = 255, message = "El motivo debe tener entre 5 y 255 caracteres")
        String motivo,

        @NotBlank(message = "Escribe tu contraseña para confirmar")
        String password,

        @NotNull(message = "Confirma que has comprobado los datos")
        @AssertTrue(message = "Confirma que has comprobado los datos")
        Boolean confirmaDocumentacion) {
}
