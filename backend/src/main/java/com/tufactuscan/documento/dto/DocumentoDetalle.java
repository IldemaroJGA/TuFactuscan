package com.tufactuscan.documento.dto;

import com.tufactuscan.documento.Documento;
import com.tufactuscan.documento.EstadoDocumento;
import com.tufactuscan.documento.ImagenDocumento;
import com.tufactuscan.documento.LineaDocumento;
import com.tufactuscan.documento.TipoDocumento;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Documento completo: datos, líneas, ficheros y albaranes vinculados.
 *
 * <p>Uso: lo devuelven {@code GET /api/documentos/{id}}, la creación y la
 * edición. Es lo que muestra la pantalla de detalle.</p>
 */
public record DocumentoDetalle(
        Long id,
        String uuid,
        TipoDocumento tipo,
        String numero,
        LocalDate fechaEmision,
        BigDecimal baseImponible,
        BigDecimal cuotaIva,
        BigDecimal total,
        EstadoDocumento estado,
        Long proveedorId,
        String proveedorNombre,
        String proveedorNif,
        Long facturaId,
        String facturaNumero,
        String textoOcr,
        String observaciones,
        Long usuarioId,
        String usuarioNombre,
        LocalDateTime creadoEn,
        LocalDateTime actualizadoEn,
        List<Linea> lineas,
        List<Fichero> ficheros,
        List<DocumentoResumen> albaranes) {

    /** Línea de detalle del documento. */
    public record Linea(Long id, int orden, String descripcion, BigDecimal cantidad,
                        BigDecimal precioUnitario, BigDecimal ivaPorcentaje, BigDecimal importe) {

        static Linea desde(LineaDocumento l) {
            return new Linea(l.getId(), l.getOrden(), l.getDescripcion(), l.getCantidad(),
                    l.getPrecioUnitario(), l.getIvaPorcentaje(), l.getImporte());
        }
    }

    /** Metadatos de un fichero (imagen o PDF); el contenido se descarga aparte (bloque 4). */
    public record Fichero(Long id, int pagina, String tipoMime, long tamanoBytes, boolean pdf) {

        static Fichero desde(ImagenDocumento i) {
            return new Fichero(i.getId(), i.getPagina(), i.getTipoMime(), i.getTamanoBytes(), i.esPdf());
        }
    }

    /** Convierte la entidad en detalle. Llamar dentro de una transacción. */
    public static DocumentoDetalle desde(Documento d) {
        var p = d.getProveedor();
        var f = d.getFactura();
        var u = d.getUsuario();
        return new DocumentoDetalle(
                d.getId(), d.getUuid(), d.getTipo(), d.getNumero(), d.getFechaEmision(),
                d.getBaseImponible(), d.getCuotaIva(), d.getTotal(), d.getEstado(),
                p != null ? p.getId() : null,
                p != null ? p.getNombre() : null,
                p != null ? p.getNif() : null,
                f != null ? f.getId() : null,
                f != null ? f.getNumero() : null,
                d.getTextoOcr(), d.getObservaciones(),
                u != null ? u.getId() : null,
                u != null ? u.getNombre() : null,
                d.getCreadoEn(), d.getActualizadoEn(),
                d.getLineas().stream().map(Linea::desde).toList(),
                d.getImagenes().stream().map(Fichero::desde).toList(),
                d.getAlbaranes().stream().filter(a -> !a.isEliminado()).map(DocumentoResumen::desde).toList());
    }
}
