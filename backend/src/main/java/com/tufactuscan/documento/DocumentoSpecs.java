package com.tufactuscan.documento;

import com.tufactuscan.documento.dto.DocumentoFiltro;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Construye la consulta del listado de documentos a partir de los filtros.
 *
 * <p>Uso: {@code documentos.findAll(DocumentoSpecs.filtrar(empresaId, filtro), pageable)}.
 * Una {@link Specification} es una condición WHERE construida con código:
 * cada filtro que viene relleno añade una condición, y los que vienen
 * vacíos se ignoran. Así no hace falta un método del repositorio por cada
 * combinación posible de filtros.</p>
 */
public final class DocumentoSpecs {

    private DocumentoSpecs() {
        // Clase de utilidades: no se instancia
    }

    /**
     * Condiciones del listado. Siempre incluye la empresa y excluye los
     * documentos eliminados; el resto depende de los filtros recibidos.
     */
    public static Specification<Documento> filtrar(Long empresaId, DocumentoFiltro f) {
        return (root, query, cb) -> {
            List<Predicate> condiciones = new ArrayList<>();

            // Obligatorias: aislamiento por empresa y sin borrados lógicos
            condiciones.add(cb.equal(root.get("empresa").get("id"), empresaId));
            condiciones.add(cb.isFalse(root.<Boolean>get("eliminado")));

            if (f == null) {
                return cb.and(condiciones.toArray(Predicate[]::new));
            }
            if (f.tipo() != null) {
                condiciones.add(cb.equal(root.get("tipo"), f.tipo()));
            }
            if (f.estado() != null) {
                condiciones.add(cb.equal(root.get("estado"), f.estado()));
            }
            if (f.proveedorId() != null) {
                condiciones.add(cb.equal(root.get("proveedor").get("id"), f.proveedorId()));
            }
            if (f.desde() != null) {
                condiciones.add(cb.greaterThanOrEqualTo(root.<LocalDate>get("fechaEmision"), f.desde()));
            }
            if (f.hasta() != null) {
                condiciones.add(cb.lessThanOrEqualTo(root.<LocalDate>get("fechaEmision"), f.hasta()));
            }
            if (f.importeMin() != null) {
                condiciones.add(cb.greaterThanOrEqualTo(root.<BigDecimal>get("total"), f.importeMin()));
            }
            if (f.importeMax() != null) {
                condiciones.add(cb.lessThanOrEqualTo(root.<BigDecimal>get("total"), f.importeMax()));
            }
            if (f.q() != null && !f.q().isBlank()) {
                String patron = "%" + f.q().trim().toLowerCase(Locale.ROOT) + "%";
                condiciones.add(cb.like(cb.lower(root.<String>get("numero")), patron));
            }
            return cb.and(condiciones.toArray(Predicate[]::new));
        };
    }
}
