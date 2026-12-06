package com.tufactuscan.sincronizacion.dto;

import com.tufactuscan.documento.dto.DocumentoDetalle;
import com.tufactuscan.proveedor.dto.ProveedorResponse;

import java.time.Instant;
import java.util.List;

/**
 * Respuesta de {@code GET /api/sync/cambios?desde=…}.
 *
 * @param servidorAhora momento de la consulta en el servidor: la app lo guarda y
 *                      lo envía como {@code desde} la próxima vez
 * @param documentos    documentos creados o modificados desde esa fecha (completos, con líneas y ficheros)
 * @param eliminados    uuid de los documentos borrados desde esa fecha (la app los quita de su copia)
 * @param proveedores   todos los proveedores de la empresa (son pocos; así la app puede
 *                      reconocer el NIF del OCR también sin conexión)
 */
public record CambiosResponse(Instant servidorAhora,
                              List<DocumentoDetalle> documentos,
                              List<String> eliminados,
                              List<ProveedorResponse> proveedores) {
}
