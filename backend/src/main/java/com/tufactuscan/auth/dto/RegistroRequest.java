package com.tufactuscan.auth.dto;

import com.tufactuscan.empresa.FormaJuridica;
import com.tufactuscan.usuario.Cargo;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Datos para registrar un cliente nuevo: su empresa y su primer usuario (ADMIN).
 *
 * <p>Uso: cuerpo de {@code POST /api/auth/registro} (ruta pública). Las
 * anotaciones validan el formato; las reglas que necesitan consultar la base
 * de datos o calcular algo (identificador válido para el tipo de empresa y
 * único, cargo propio del tipo de empresa, email único, contraseñas iguales)
 * las comprueba AuthService.</p>
 *
 * <pre>
 * {
 *   "formaJuridica": "SL", "cargo": "ADMINISTRADOR_UNICO",
 *   "nombre": "Ildemaro", "apellidos": "Gotera Pérez",
 *   "email": "admin@tallergotera.es",
 *   "password": "Admin1234!", "passwordConfirmacion": "Admin1234!",
 *   "razonSocial": "Taller Mecánico Gotera S.L.", "nombreComercial": "Taller Gotera",
 *   "nif": "B12345674", "emailEmpresa": "facturas@tallergotera.es",
 *   "direccion": "C/ Mayor 10", "codigoPostal": "28013",
 *   "municipio": "Madrid", "provincia": "Madrid", "telefono": "600111222",
 *   "aceptaPrivacidad": true
 * }
 * </pre>
 */
public record RegistroRequest(

        // ----- Tipo de empresa y cargo del responsable -----

        @NotNull(message = "Elige el tipo de empresa")
        FormaJuridica formaJuridica,

        @NotNull(message = "Elige tu cargo en la empresa")
        Cargo cargo,

        // ----- Persona que se registra (será el ADMIN de la empresa) -----

        @NotBlank(message = "El nombre es obligatorio")
        @Size(min = 2, max = 100, message = "El nombre debe tener entre 2 y 100 caracteres")
        String nombre,

        @NotBlank(message = "Los apellidos son obligatorios")
        @Size(min = 2, max = 150, message = "Los apellidos deben tener entre 2 y 150 caracteres")
        String apellidos,

        @NotBlank(message = "El correo electrónico es obligatorio")
        @Email(message = "No es un correo electrónico válido")
        @Size(max = 150)
        String email,

        @NotBlank(message = "La contraseña es obligatoria")
        @Size(min = 8, max = 100, message = "La contraseña debe tener entre 8 y 100 caracteres")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "La contraseña debe tener al menos una letra y un número")
        String password,

        @NotBlank(message = "Repite la contraseña")
        String passwordConfirmacion,

        // ----- Empresa (el cliente de TuFactuScan) -----

        @NotBlank(message = "La razón social es obligatoria")
        @Size(min = 2, max = 150, message = "La razón social debe tener entre 2 y 150 caracteres")
        String razonSocial,

        @Size(max = 150, message = "El nombre comercial no puede superar los 150 caracteres")
        String nombreComercial,

        @NotBlank(message = "El NIF/DNI es obligatorio")
        @Size(max = 15)
        String nif,

        @NotBlank(message = "El correo de la empresa es obligatorio")
        @Email(message = "No es un correo electrónico válido")
        @Size(max = 150)
        String emailEmpresa,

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

        @NotBlank(message = "El teléfono es obligatorio")
        @Pattern(regexp = "^(\\+34)?[6789]\\d{8}$", message = "Teléfono no válido (9 cifras, con +34 opcional)")
        String telefono,

        // ----- Consentimiento (RGPD) -----

        @NotNull(message = "Debes aceptar la política de privacidad")
        @AssertTrue(message = "Debes aceptar la política de privacidad")
        Boolean aceptaPrivacidad) {
}
