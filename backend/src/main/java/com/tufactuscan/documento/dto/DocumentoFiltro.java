package com.tufactuscan.documento.dto;

import com.tufactuscan.documento.EstadoDocumento;
import com.tufactuscan.documento.TipoDocumento;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Filtros opcionales del listado de documentos.
 *
 * <p>Uso: Spring rellena este record a partir de los parámetros de la URL:
 * {@code GET /api/documentos?tipo=FACTURA&estado=PENDIENTE&desde=2026-10-01&hasta=2026-11-30&proveedorId=1&importeMin=100&q=F-2026}.
 * Cualquier filtro que no se envíe se ignora.</p>
 *
 * @param q texto a buscar en el número de documento
 */
public record DocumentoFiltro(
        TipoDocumento tipo,
        EstadoDocumento estado,
        Long proveedorId,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate desde,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate hasta,
        BigDecimal importeMin,
        BigDecimal importeMax,
        String q) {
}
