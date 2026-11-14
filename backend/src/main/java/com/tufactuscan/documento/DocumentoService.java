package com.tufactuscan.documento;

import com.tufactuscan.comun.dto.PaginaResponse;
import com.tufactuscan.comun.error.ConflictoException;
import com.tufactuscan.comun.error.NoEncontradoException;
import com.tufactuscan.comun.seguridad.UsuarioActual;
import com.tufactuscan.documento.dto.*;
import com.tufactuscan.empresa.EmpresaRepository;
import com.tufactuscan.proveedor.Proveedor;
import com.tufactuscan.proveedor.ProveedorService;
import com.tufactuscan.usuario.UsuarioRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

/**
 * Lógica de negocio de facturas y albaranes.
 *
 * <p>Uso: lo llama {@link DocumentoController}. Aplica las reglas de negocio
 * del documento de requisitos:</p>
 * <ol>
 *   <li>Todo se filtra por la empresa del usuario autenticado.</li>
 *   <li>Un EMPLEADO solo edita o borra los documentos que escaneó él; el ADMIN, todos.</li>
 *   <li>Cambiar el estado y vincular albaranes es solo del ADMIN (se comprueba en el controlador).</li>
 *   <li>Solo un ALBARÁN se vincula a una FACTURA, ambos del mismo proveedor.</li>
 *   <li>El borrado es lógico ({@code eliminado = true}) para poder sincronizarlo.</li>
 * </ol>
 */
@Service
public class DocumentoService {

    private final DocumentoRepository documentos;
    private final EmpresaRepository empresas;
    private final UsuarioRepository usuarios;
    private final ProveedorService proveedorService;

    public DocumentoService(DocumentoRepository documentos, EmpresaRepository empresas,
                            UsuarioRepository usuarios, ProveedorService proveedorService) {
        this.documentos = documentos;
        this.empresas = empresas;
        this.usuarios = usuarios;
        this.proveedorService = proveedorService;
    }

    // =================================================================
    // Consultas
    // =================================================================

    /** Listado paginado con filtros opcionales. */
    @Transactional(readOnly = true)
    public PaginaResponse<DocumentoResumen> listar(DocumentoFiltro filtro, Pageable paginacion) {
        Long empresaId = UsuarioActual.obtener().empresaId();
        var pagina = documentos.findAll(DocumentoSpecs.filtrar(empresaId, filtro), paginacion);
        return PaginaResponse.desde(pagina, DocumentoResumen::desde);
    }

    /** Detalle completo de un documento de la empresa. */
    @Transactional(readOnly = true)
    public DocumentoDetalle obtener(Long id) {
        return DocumentoDetalle.desde(buscar(id));
    }

    // =================================================================
    // Crear, editar, borrar
    // =================================================================

    /**
     * Crea un documento en estado PENDIENTE a nombre del usuario actual.
     *
     * @throws ConflictoException si el uuid ya existe (el documento ya se subió)
     */
    @Transactional
    public DocumentoDetalle crear(DocumentoRequest datos) {
        UsuarioActual actual = UsuarioActual.obtener();
        String uuid = datos.uuid().toLowerCase(java.util.Locale.ROOT);
        if (documentos.findByUuid(uuid).isPresent()) {
            throw new ConflictoException("Este documento ya existe (uuid repetido)");
        }

        Documento doc = new Documento(uuid, empresas.getReferenceById(actual.empresaId()), datos.tipo());
        doc.setUsuario(usuarios.getReferenceById(actual.id()));
        copiarDatos(datos, doc, actual.empresaId());
        return DocumentoDetalle.desde(documentos.save(doc));
    }

    /** Edita los datos de un documento (no su estado ni sus vínculos). */
    @Transactional
    public DocumentoDetalle actualizar(Long id, DocumentoRequest datos) {
        UsuarioActual actual = UsuarioActual.obtener();
        Documento doc = buscar(id);
        comprobarPuedeModificar(doc, actual);

        // Cambio de tipo: una factura con albaranes no puede pasar a albarán,
        // y un albarán que pasa a factura deja de estar vinculado.
        if (doc.esFactura() && datos.tipo() == TipoDocumento.ALBARAN && tieneAlbaranesActivos(doc)) {
            throw new ConflictoException("La factura tiene albaranes vinculados: desvincúlalos antes de cambiar el tipo");
        }
        if (doc.esAlbaran() && datos.tipo() == TipoDocumento.FACTURA) {
            doc.setFactura(null);
        }
        doc.setTipo(datos.tipo());
        copiarDatos(datos, doc, actual.empresaId());
        return DocumentoDetalle.desde(doc);
    }

    /**
     * Borrado lógico. Si es una factura, sus albaranes quedan sin vincular;
     * si es un albarán, se desvincula de su factura.
     */
    @Transactional
    public void borrar(Long id) {
        UsuarioActual actual = UsuarioActual.obtener();
        Documento doc = buscar(id);
        comprobarPuedeModificar(doc, actual);

        doc.getAlbaranes().forEach(a -> a.setFactura(null));
        doc.setFactura(null);
        doc.setEliminado(true);
    }

    /** Cambia el estado (PENDIENTE, REVISADO, PAGADO). Solo ADMIN. */
    @Transactional
    public DocumentoDetalle cambiarEstado(Long id, EstadoDocumento estado) {
        Documento doc = buscar(id);
        doc.setEstado(estado);
        return DocumentoDetalle.desde(doc);
    }

    // =================================================================
    // Vinculación albarán - factura
    // =================================================================

    /**
     * Vincula albaranes a una factura. Solo ADMIN.
     *
     * @throws ConflictoException si algún documento no cumple las reglas
     */
    @Transactional
    public VinculacionResponse vincular(Long facturaId, List<Long> albaranIds) {
        Documento factura = buscar(facturaId);
        if (!factura.esFactura()) {
            throw new ConflictoException("Solo se pueden vincular albaranes a una factura");
        }
        if (factura.getProveedor() == null) {
            throw new ConflictoException("Asigna un proveedor a la factura antes de vincular albaranes");
        }

        for (Long albaranId : albaranIds.stream().distinct().toList()) {
            Documento albaran = buscar(albaranId);
            validarAlbaranParaVincular(albaran, factura);
            albaran.setFactura(factura);
            if (!factura.getAlbaranes().contains(albaran)) {
                factura.getAlbaranes().add(albaran);
            }
        }
        return resumenVinculacion(factura);
    }

    /** Quita un albarán de una factura. Solo ADMIN. */
    @Transactional
    public VinculacionResponse desvincular(Long facturaId, Long albaranId) {
        Documento factura = buscar(facturaId);
        Documento albaran = buscar(albaranId);
        if (albaran.getFactura() == null || !albaran.getFactura().getId().equals(factura.getId())) {
            throw new ConflictoException("Ese albarán no está vinculado a esta factura");
        }
        albaran.setFactura(null);
        factura.getAlbaranes().remove(albaran);
        return resumenVinculacion(factura);
    }

    // =================================================================
    // Métodos auxiliares
    // =================================================================

    /** Busca un documento activo de la empresa del usuario, o lanza 404. */
    private Documento buscar(Long id) {
        Long empresaId = UsuarioActual.obtener().empresaId();
        return documentos.findByIdAndEmpresaIdAndEliminadoFalse(id, empresaId)
                .orElseThrow(() -> new NoEncontradoException("Documento no encontrado"));
    }

    /** Regla 2: el empleado solo modifica lo suyo. Lanza 403 si no puede. */
    private void comprobarPuedeModificar(Documento doc, UsuarioActual actual) {
        if (actual.esAdmin()) {
            return;
        }
        boolean esSuyo = doc.getUsuario() != null && Objects.equals(doc.getUsuario().getId(), actual.id());
        if (!esSuyo) {
            throw new AccessDeniedException("Solo puedes modificar los documentos que has escaneado tú");
        }
    }

    /** Regla 4: comprueba que un documento se puede vincular a la factura. */
    private void validarAlbaranParaVincular(Documento albaran, Documento factura) {
        String nombre = albaran.getNumero() != null ? albaran.getNumero() : "#" + albaran.getId();
        if (!albaran.esAlbaran()) {
            throw new ConflictoException("El documento " + nombre + " no es un albarán");
        }
        if (albaran.getProveedor() == null
                || !albaran.getProveedor().getId().equals(factura.getProveedor().getId())) {
            throw new ConflictoException("El albarán " + nombre + " no es del mismo proveedor que la factura");
        }
        Documento facturaActual = albaran.getFactura();
        if (facturaActual != null && !facturaActual.getId().equals(factura.getId())) {
            throw new ConflictoException("El albarán " + nombre + " ya está vinculado a otra factura");
        }
    }

    /** Calcula si la suma de los albaranes cuadra con el total de la factura. */
    private VinculacionResponse resumenVinculacion(Documento factura) {
        List<Documento> activos = factura.getAlbaranes().stream().filter(a -> !a.isEliminado()).toList();
        BigDecimal suma = activos.stream()
                .map(a -> a.getTotal() != null ? a.getTotal() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal total = factura.getTotal() != null ? factura.getTotal() : BigDecimal.ZERO;
        BigDecimal diferencia = total.subtract(suma);
        return new VinculacionResponse(factura.getId(), total, suma, diferencia,
                diferencia.compareTo(BigDecimal.ZERO) == 0,
                activos.stream().map(DocumentoResumen::desde).toList());
    }

    /** Indica si una factura tiene algún albarán vinculado sin borrar. */
    private boolean tieneAlbaranesActivos(Documento factura) {
        return factura.getAlbaranes().stream().anyMatch(a -> !a.isEliminado());
    }

    /** Copia los campos editables del DTO al documento, incluidas las líneas. */
    private void copiarDatos(DocumentoRequest datos, Documento doc, Long empresaId) {
        Proveedor proveedor = (datos.proveedorId() != null)
                ? proveedorService.buscarEntidad(datos.proveedorId(), empresaId)
                : null;
        doc.setProveedor(proveedor);
        doc.setNumero(vacioANull(datos.numero()));
        doc.setFechaEmision(datos.fechaEmision());
        doc.setBaseImponible(datos.baseImponible());
        doc.setCuotaIva(datos.cuotaIva());
        doc.setTotal(datos.total());
        doc.setTextoOcr(vacioANull(datos.textoOcr()));
        doc.setObservaciones(vacioANull(datos.observaciones()));

        // Las líneas se sustituyen enteras: orphanRemoval borra las que ya no vienen
        doc.getLineas().clear();
        if (datos.lineas() != null) {
            short orden = 1;
            for (LineaRequest l : datos.lineas()) {
                LineaDocumento linea = new LineaDocumento(orden++, l.descripcion().trim(), l.cantidad());
                linea.setPrecioUnitario(l.precioUnitario());
                linea.setIvaPorcentaje(l.ivaPorcentaje());
                linea.setImporte(l.importe());
                doc.addLinea(linea);
            }
        }
    }

    /** Convierte cadenas vacías en null. */
    private String vacioANull(String texto) {
        return (texto == null || texto.isBlank()) ? null : texto.trim();
    }
}
