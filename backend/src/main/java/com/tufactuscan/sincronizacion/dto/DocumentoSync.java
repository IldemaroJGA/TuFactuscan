package com.tufactuscan.sincronizacion.dto;

import com.tufactuscan.documento.dto.DocumentoRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/**
 * Un documento creado, editado o borrado en el móvil sin conexión.
 *
 * <p>Uso: elemento de {@link SubidaSyncRequest}. Ejemplo:</p>
 * <pre>
 * {
 *   "documento": { "uuid": "…", "tipo": "FACTURA", "numero": "RN-2026-0412", "total": 458.83, … },
 *   "modificadoEn": "2026-12-07T09:15:00Z",
 *   "eliminado": false,
 *   "proveedorNif": "A11111119", "proveedorNombre": "Recambios Norte S.A."
 * }
 * </pre>
 *
 * @param documento       los mismos datos que al crear un documento (incluye el uuid)
 * @param modificadoEn    cuándo se modificó en el móvil (instante UTC); decide los conflictos
 * @param eliminado       true si se borró en el móvil
 * @param proveedorNif    sin conexión el móvil no puede dar de alta proveedores: si viene el NIF
 *                        y no hay proveedorId, el servidor lo busca o lo crea
 * @param proveedorNombre nombre para el proveedor nuevo
 */
public record DocumentoSync(
        @NotNull(message = "Faltan los datos del documento")
        @Valid
        DocumentoRequest documento,

        @NotNull(message = "Falta la fecha de modificación")
        Instant modificadoEn,

        boolean eliminado,

        @Size(max = 15)
        String proveedorNif,

        @Size(max = 150)
        String proveedorNombre) {
}
