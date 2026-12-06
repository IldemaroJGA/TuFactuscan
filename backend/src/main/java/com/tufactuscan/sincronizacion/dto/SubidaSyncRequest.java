package com.tufactuscan.sincronizacion.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Cuerpo de {@code POST /api/sync/subir}: lote de documentos pendientes del móvil.
 *
 * <p>Los documentos NO se validan aquí en bloque (no lleva @Valid en la lista):
 * se validan uno a uno en el servicio, para que un documento con errores no
 * impida subir los demás.</p>
 */
public record SubidaSyncRequest(
        @NotNull(message = "Falta la lista de documentos")
        @Size(max = 100, message = "Como máximo 100 documentos por envío")
        List<DocumentoSync> documentos) {
}
