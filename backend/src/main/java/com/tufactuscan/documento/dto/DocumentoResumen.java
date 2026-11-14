package com.tufactuscan.documento.dto;

import com.tufactuscan.documento.Documento;
import com.tufactuscan.documento.EstadoDocumento;
import com.tufactuscan.documento.TipoDocumento;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Versión reducida de un documento para los listados.
 *
 * <p>Uso: lo devuelve {@code GET /api/documentos}. Lleva solo lo que se
 * muestra en la lista de la app y del panel (sin líneas ni texto OCR), para
 * que la respuesta sea ligera.</p>
 */
public record DocumentoResumen(
        Long id,
        String uuid,
        TipoDocumento tipo,
        String numero,
        LocalDate fechaEmision,
        BigDecimal total,
        EstadoDocumento estado,
        Long proveedorId,
        String proveedorNombre,
        Long facturaId,
        String facturaNumero,
        int numAlbaranes,
        LocalDateTime actualizadoEn) {

    /** Convierte la entidad en resumen. Llamar dentro de una transacción. */
    public static DocumentoResumen desde(Documento d) {
        return new DocumentoResumen(
                d.getId(),
                d.getUuid(),
                d.getTipo(),
                d.getNumero(),
                d.getFechaEmision(),
                d.getTotal(),
                d.getEstado(),
                d.getProveedor() != null ? d.getProveedor().getId() : null,
                d.getProveedor() != null ? d.getProveedor().getNombre() : null,
                d.getFactura() != null ? d.getFactura().getId() : null,
                d.getFactura() != null ? d.getFactura().getNumero() : null,
                (int) d.getAlbaranes().stream().filter(a -> !a.isEliminado()).count(),
                d.getActualizadoEn());
    }
}
