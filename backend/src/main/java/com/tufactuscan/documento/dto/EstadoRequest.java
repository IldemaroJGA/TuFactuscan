package com.tufactuscan.documento.dto;

import com.tufactuscan.documento.EstadoDocumento;
import jakarta.validation.constraints.NotNull;

/**
 * Cuerpo de {@code PATCH /api/documentos/{id}/estado}.
 *
 * <p>Uso: {@code {"estado":"PAGADO"}}. Solo lo puede usar un ADMIN.</p>
 */
public record EstadoRequest(
        @NotNull(message = "El estado es obligatorio (PENDIENTE, REVISADO o PAGADO)")
        EstadoDocumento estado) {
}
