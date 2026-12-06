package com.tufactuscan.sincronizacion;

import com.tufactuscan.comun.error.ConflictoException;
import com.tufactuscan.comun.error.DatosInvalidosException;
import com.tufactuscan.comun.error.NoEncontradoException;
import com.tufactuscan.comun.seguridad.UsuarioActual;
import com.tufactuscan.comun.validacion.ValidadorNif;
import com.tufactuscan.documento.Documento;
import com.tufactuscan.documento.DocumentoRepository;
import com.tufactuscan.documento.DocumentoService;
import com.tufactuscan.documento.dto.DocumentoDetalle;
import com.tufactuscan.documento.dto.DocumentoRequest;
import com.tufactuscan.proveedor.Proveedor;
import com.tufactuscan.proveedor.ProveedorRepository;
import com.tufactuscan.proveedor.ProveedorService;
import com.tufactuscan.proveedor.dto.ProveedorRequest;
import com.tufactuscan.sincronizacion.dto.CambiosResponse;
import com.tufactuscan.sincronizacion.dto.DocumentoSync;
import com.tufactuscan.sincronizacion.dto.ResultadoSync;
import com.tufactuscan.sincronizacion.dto.ResultadoSync.Estado;
import jakarta.validation.Validator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Sincronización con la app móvil para trabajar sin conexión (RF11, CU03).
 *
 * <p>Uso: lo llama {@link SincronizacionController}. Funciona en dos pasos:</p>
 * <ol>
 *   <li>{@link #subir}: el móvil envía lo que creó, editó o borró sin conexión.
 *       Cada documento se identifica por su uuid (generado en el móvil), así que
 *       reenviar el mismo lote nunca duplica documentos.</li>
 *   <li>{@link #cambios}: el móvil descarga lo que han cambiado otros usuarios
 *       desde su última sincronización.</li>
 * </ol>
 *
 * <p>Conflictos (regla de negocio 3): si el documento se modificó en el
 * servidor después que en el móvil, gana el servidor y el resultado es
 * DESCARTADO. Un documento borrado en el servidor no se recupera desde el móvil.</p>
 *
 * <p>Se reutilizan las operaciones de {@link DocumentoService}, así se aplican
 * exactamente las mismas reglas que con conexión (permisos, empresa, tipos…).</p>
 */
@Service
public class SincronizacionService {

    private static final Logger log = LoggerFactory.getLogger(SincronizacionService.class);

    private final DocumentoService documentoService;
    private final DocumentoRepository documentos;
    private final ProveedorService proveedorService;
    private final ProveedorRepository proveedores;
    private final Validator validador;

    public SincronizacionService(DocumentoService documentoService, DocumentoRepository documentos,
                                 ProveedorService proveedorService, ProveedorRepository proveedores,
                                 Validator validador) {
        this.documentoService = documentoService;
        this.documentos = documentos;
        this.proveedorService = proveedorService;
        this.proveedores = proveedores;
        this.validador = validador;
    }

    /**
     * Aplica en el servidor los cambios hechos en el móvil, documento a documento.
     *
     * <p>No es @Transactional a propósito: cada documento se guarda en su propia
     * transacción (la de DocumentoService). Así, si uno falla, los demás se
     * guardan igualmente y el resultado indica cuál falló y por qué.</p>
     */
    public List<ResultadoSync> subir(List<DocumentoSync> lote) {
        return lote.stream().map(this::subirUno).toList();
    }

    /**
     * Documentos y proveedores cambiados desde {@code desde} (o todo, si es null).
     * Incluye los borrados para que el móvil los quite de su copia.
     */
    @Transactional(readOnly = true)
    public CambiosResponse cambios(Instant desde) {
        Long empresaId = UsuarioActual.obtener().empresaId();
        // MySQL guarda las fechas con precisión de segundos: se devuelve la hora redondeada
        // y se consulta con un segundo de margen. Puede repetirse algún documento, pero nunca
        // se pierde ninguno (y aplicar dos veces el mismo cambio en el móvil no tiene efecto).
        Instant ahora = Instant.now().truncatedTo(ChronoUnit.SECONDS);

        List<Documento> lista = (desde == null)
                ? documentos.findByEmpresaIdAndEliminadoFalseOrderByFechaEmisionDesc(empresaId)
                : documentos.findByEmpresaIdAndActualizadoEnAfter(empresaId, aHoraServidor(desde).minusSeconds(1));

        List<DocumentoDetalle> activos = lista.stream()
                .filter(d -> !d.isEliminado())
                .sorted(Comparator.comparing(Documento::getActualizadoEn))
                .map(DocumentoDetalle::desde)
                .toList();
        List<String> eliminados = lista.stream().filter(Documento::isEliminado).map(Documento::getUuid).toList();

        return new CambiosResponse(ahora, activos, eliminados, proveedorService.listar(null));
    }

    // ----- Un documento -----

    private ResultadoSync subirUno(DocumentoSync item) {
        String uuid = (item != null && item.documento() != null && item.documento().uuid() != null)
                ? item.documento().uuid().toLowerCase(Locale.ROOT) : null;
        try {
            String error = primerError(item);
            if (error != null) {
                return ResultadoSync.rechazado(uuid, error);
            }
            UsuarioActual actual = UsuarioActual.obtener();
            Optional<Documento> existente = documentos.findByUuid(uuid);

            if (existente.isEmpty()) {
                if (item.eliminado()) {
                    // Se creó y se borró en el móvil sin llegar a subirse: no hay nada que hacer
                    return new ResultadoSync(uuid, null, Estado.ELIMINADO, "No llegó a subirse; no hay nada que borrar", null);
                }
                DocumentoDetalle creado = documentoService.crear(conProveedor(item, actual));
                return new ResultadoSync(uuid, creado.id(), Estado.CREADO, null, creado.actualizadoEn());
            }

            Documento doc = existente.get();
            if (!doc.getEmpresa().getId().equals(actual.empresaId())) {
                // Un uuid de otra empresa: se responde igual que si no existiera, sin dar pistas
                return ResultadoSync.rechazado(uuid, "El identificador del documento no es válido");
            }
            if (doc.isEliminado()) {
                return new ResultadoSync(uuid, doc.getId(), Estado.ELIMINADO, "El documento se eliminó en el servidor", doc.getActualizadoEn());
            }
            if (doc.getActualizadoEn().isAfter(aHoraServidor(item.modificadoEn()))) {
                return new ResultadoSync(uuid, doc.getId(), Estado.DESCARTADO,
                        "En el servidor hay una versión más reciente", doc.getActualizadoEn());
            }
            if (item.eliminado()) {
                documentoService.borrar(doc.getId());
                return new ResultadoSync(uuid, doc.getId(), Estado.ELIMINADO, null, fechaActual(uuid));
            }
            documentoService.actualizar(doc.getId(), conProveedor(item, actual));
            return new ResultadoSync(uuid, doc.getId(), Estado.ACTUALIZADO, null, fechaActual(uuid));

        } catch (AccessDeniedException | ConflictoException | NoEncontradoException | DatosInvalidosException e) {
            return ResultadoSync.rechazado(uuid, e.getMessage());
        } catch (DataIntegrityViolationException e) {
            log.warn("Documento {} rechazado por la base de datos", uuid, e);
            return ResultadoSync.rechazado(uuid, "Los datos del documento no son válidos");
        }
    }

    /** Valida un documento del lote y devuelve el primer error, o null si es correcto. */
    private String primerError(DocumentoSync item) {
        if (item == null) {
            return "Documento vacío";
        }
        return validador.validate(item).stream()
                .map(v -> v.getPropertyPath() + ": " + v.getMessage())
                .sorted()
                .findFirst()
                .orElse(null);
    }

    /**
     * Si el documento trae el NIF del proveedor pero no su id (se escaneó sin
     * conexión), busca el proveedor por NIF o lo da de alta, y devuelve los
     * datos del documento con el proveedorId ya resuelto.
     */
    private DocumentoRequest conProveedor(DocumentoSync item, UsuarioActual actual) {
        DocumentoRequest d = item.documento();
        String nif = ValidadorNif.normalizar(item.proveedorNif());
        if (d.proveedorId() != null || nif == null) {
            return d;
        }
        Long proveedorId = proveedores.findByEmpresaIdAndNif(actual.empresaId(), nif)
                .map(Proveedor::getId)
                .orElseGet(() -> {
                    String nombre = (item.proveedorNombre() == null || item.proveedorNombre().isBlank())
                            ? "Proveedor " + nif : item.proveedorNombre().trim();
                    return proveedorService.crear(new ProveedorRequest(nombre, nif, null, null, null)).id();
                });
        return new DocumentoRequest(d.uuid(), d.tipo(), proveedorId, d.numero(), d.fechaEmision(),
                d.baseImponible(), d.cuotaIva(), d.total(), d.textoOcr(), d.observaciones(), d.lineas());
    }

    /** Fecha de actualización ya guardada (tras cerrar la transacción del cambio). */
    private LocalDateTime fechaActual(String uuid) {
        return documentos.findByUuid(uuid).map(Documento::getActualizadoEn).orElse(null);
    }

    /** El móvil envía instantes UTC; el servidor guarda la hora local (Europe/Madrid). */
    private static LocalDateTime aHoraServidor(Instant instante) {
        return LocalDateTime.ofInstant(instante, ZoneId.systemDefault());
    }
}
