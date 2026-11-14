package com.tufactuscan.documento;

import com.tufactuscan.comun.dto.PaginaResponse;
import com.tufactuscan.documento.dto.*;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Endpoints de facturas y albaranes ({@code /api/documentos}).
 *
 * <p>Uso: el controlador solo traduce HTTP ↔ servicio; las reglas de negocio
 * están en {@link DocumentoService}. Las acciones exclusivas del ADMIN se
 * marcan con {@code @PreAuthorize}.</p>
 *
 * <p>Paginación: {@code ?page=0&size=20&sort=fechaEmision,desc} (valores por
 * defecto). Campos ordenables: fechaEmision, total, numero, estado, actualizadoEn.</p>
 */
@RestController
@RequestMapping("/api/documentos")
public class DocumentoController {

    private final DocumentoService servicio;

    public DocumentoController(DocumentoService servicio) {
        this.servicio = servicio;
    }

    /** GET /api/documentos: listado paginado con filtros (ver {@link DocumentoFiltro}). */
    @GetMapping
    public PaginaResponse<DocumentoResumen> listar(
            DocumentoFiltro filtro,
            @PageableDefault(size = 20, sort = "fechaEmision", direction = Sort.Direction.DESC) Pageable paginacion) {
        return servicio.listar(filtro, paginacion);
    }

    /** GET /api/documentos/{id}: detalle con líneas, ficheros y albaranes. */
    @GetMapping("/{id}")
    public DocumentoDetalle obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    /** POST /api/documentos: crea un documento (201 Created). */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentoDetalle crear(@Valid @RequestBody DocumentoRequest datos) {
        return servicio.crear(datos);
    }

    /** PUT /api/documentos/{id}: edita los datos (el empleado, solo los suyos). */
    @PutMapping("/{id}")
    public DocumentoDetalle actualizar(@PathVariable Long id, @Valid @RequestBody DocumentoRequest datos) {
        return servicio.actualizar(id, datos);
    }

    /** DELETE /api/documentos/{id}: borrado lógico (204 No Content). */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void borrar(@PathVariable Long id) {
        servicio.borrar(id);
    }

    /** PATCH /api/documentos/{id}/estado: cambia el estado. Solo ADMIN. */
    @PatchMapping("/{id}/estado")
    @PreAuthorize("hasRole('ADMIN')")
    public DocumentoDetalle cambiarEstado(@PathVariable Long id, @Valid @RequestBody EstadoRequest datos) {
        return servicio.cambiarEstado(id, datos.estado());
    }

    /** PUT /api/documentos/{facturaId}/albaranes: vincula albaranes a una factura. Solo ADMIN. */
    @PutMapping("/{facturaId}/albaranes")
    @PreAuthorize("hasRole('ADMIN')")
    public VinculacionResponse vincular(@PathVariable Long facturaId, @Valid @RequestBody VincularRequest datos) {
        return servicio.vincular(facturaId, datos.albaranIds());
    }

    /** DELETE /api/documentos/{facturaId}/albaranes/{albaranId}: desvincula un albarán. Solo ADMIN. */
    @DeleteMapping("/{facturaId}/albaranes/{albaranId}")
    @PreAuthorize("hasRole('ADMIN')")
    public VinculacionResponse desvincular(@PathVariable Long facturaId, @PathVariable Long albaranId) {
        return servicio.desvincular(facturaId, albaranId);
    }
}
