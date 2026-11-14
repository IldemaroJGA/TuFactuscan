package com.tufactuscan.documento.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/**
 * Cuerpo de {@code PUT /api/documentos/{facturaId}/albaranes}.
 *
 * <p>Uso: {@code {"albaranIds":[2,3]}}: vincula esos albaranes a la factura.</p>
 */
public record VincularRequest(
        @NotEmpty(message = "Indica al menos un albarán")
        List<@NotNull Long> albaranIds) {
}
