package com.tufactuscan.proveedor;

import com.tufactuscan.comun.error.ConflictoException;
import com.tufactuscan.comun.error.DatosInvalidosException;
import com.tufactuscan.comun.error.NoEncontradoException;
import com.tufactuscan.comun.seguridad.UsuarioActual;
import com.tufactuscan.comun.validacion.ValidadorNif;
import com.tufactuscan.empresa.Empresa;
import com.tufactuscan.empresa.EmpresaRepository;
import com.tufactuscan.proveedor.dto.ProveedorRequest;
import com.tufactuscan.proveedor.dto.ProveedorResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Lógica de gestión de proveedores.
 *
 * <p>Uso: lo llama {@link ProveedorController}. Todas las operaciones
 * trabajan solo con la empresa del usuario autenticado. Otros módulos
 * (documentos) usan {@link #buscarEntidad(Long, Long)} para obtener un
 * proveedor validando que es de la misma empresa.</p>
 */
@Service
public class ProveedorService {

    private final ProveedorRepository proveedores;
    private final EmpresaRepository empresas;

    public ProveedorService(ProveedorRepository proveedores, EmpresaRepository empresas) {
        this.proveedores = proveedores;
        this.empresas = empresas;
    }

    /** Lista los proveedores; si {@code texto} tiene contenido, filtra por nombre o NIF. */
    @Transactional(readOnly = true)
    public List<ProveedorResponse> listar(String texto) {
        Long empresaId = UsuarioActual.obtener().empresaId();
        List<Proveedor> lista = (texto == null || texto.isBlank())
                ? proveedores.findByEmpresaIdOrderByNombreAsc(empresaId)
                : proveedores.buscar(empresaId, texto.trim());
        return lista.stream().map(ProveedorResponse::desde).toList();
    }

    /** Devuelve un proveedor de la empresa o lanza 404. */
    @Transactional(readOnly = true)
    public ProveedorResponse obtener(Long id) {
        return ProveedorResponse.desde(buscarEntidad(id, UsuarioActual.obtener().empresaId()));
    }

    /** Busca por NIF (lo usa la app tras el OCR para asignar el proveedor automáticamente). */
    @Transactional(readOnly = true)
    public ProveedorResponse obtenerPorNif(String nif) {
        Long empresaId = UsuarioActual.obtener().empresaId();
        return proveedores.findByEmpresaIdAndNif(empresaId, normalizarNif(nif))
                .map(ProveedorResponse::desde)
                .orElseThrow(() -> new NoEncontradoException("No hay ningún proveedor con ese NIF"));
    }

    /** Crea un proveedor. Lanza 409 si ya existe otro con el mismo NIF en la empresa. */
    @Transactional
    public ProveedorResponse crear(ProveedorRequest datos) {
        Long empresaId = UsuarioActual.obtener().empresaId();
        String nif = normalizarNif(datos.nif());
        comprobarNif(empresaId, nif, null);

        Empresa empresa = empresas.getReferenceById(empresaId);
        Proveedor proveedor = new Proveedor(empresa, datos.nombre().trim(), nif);
        copiarDatos(datos, proveedor);
        return ProveedorResponse.desde(proveedores.save(proveedor));
    }

    /** Modifica un proveedor existente de la empresa. */
    @Transactional
    public ProveedorResponse actualizar(Long id, ProveedorRequest datos) {
        Long empresaId = UsuarioActual.obtener().empresaId();
        Proveedor proveedor = buscarEntidad(id, empresaId);
        String nif = normalizarNif(datos.nif());
        comprobarNif(empresaId, nif, id);

        proveedor.setNombre(datos.nombre().trim());
        proveedor.setNif(nif);
        copiarDatos(datos, proveedor);
        return ProveedorResponse.desde(proveedor);   // los cambios se guardan al cerrar la transacción
    }

    /**
     * Borra un proveedor. Sus documentos no se borran: la base de datos les
     * pone {@code proveedor_id = NULL} (ON DELETE SET NULL).
     */
    @Transactional
    public void borrar(Long id) {
        Proveedor proveedor = buscarEntidad(id, UsuarioActual.obtener().empresaId());
        proveedores.delete(proveedor);
    }

    /**
     * Obtiene la entidad comprobando que pertenece a la empresa.
     * Público para que otros módulos (documentos) puedan reutilizarlo.
     */
    @Transactional(readOnly = true)
    public Proveedor buscarEntidad(Long id, Long empresaId) {
        return proveedores.findByIdAndEmpresaId(id, empresaId)
                .orElseThrow(() -> new NoEncontradoException("Proveedor no encontrado"));
    }

    // ----- Métodos auxiliares -----

    /** Copia los campos opcionales del DTO a la entidad. */
    private void copiarDatos(ProveedorRequest datos, Proveedor proveedor) {
        proveedor.setEmail(vacioANull(datos.email()));
        proveedor.setTelefono(vacioANull(datos.telefono()));
        proveedor.setDireccion(vacioANull(datos.direccion()));
    }

    /**
     * Reglas del NIF de un proveedor (el NIF es opcional):
     * <ol>
     *   <li>Si se indica, debe ser válido (letra o dígito de control). 400 si no.</li>
     *   <li>No puede ser el NIF de la propia empresa: en una factura recibida,
     *       ese NIF es el del cliente, nunca el del proveedor. 400 si lo es.</li>
     *   <li>No puede repetirse entre los proveedores de la empresa. 409 si se repite.</li>
     * </ol>
     */
    private void comprobarNif(Long empresaId, String nif, Long idActual) {
        if (nif == null) {
            return;
        }
        if (!ValidadorNif.esValido(nif)) {
            throw new DatosInvalidosException("nif", "El NIF no es válido: revisa la letra o el dígito de control");
        }
        String nifEmpresa = empresas.findById(empresaId).map(Empresa::getNif).orElse(null);
        if (nif.equals(nifEmpresa)) {
            throw new DatosInvalidosException("nif",
                    "El NIF " + nif + " corresponde a tu empresa, que figura como cliente en la factura. "
                            + "Indica el NIF del proveedor que la emite.");
        }
        proveedores.findByEmpresaIdAndNif(empresaId, nif)
                .filter(p -> !p.getId().equals(idActual))
                .ifPresent(p -> {
                    throw new ConflictoException("Ya existe un proveedor con el NIF " + nif);
                });
    }

    /** Quita espacios, guiones y puntos y pasa a mayúsculas: "b-1234 5674" -> "B12345674". */
    private String normalizarNif(String nif) {
        return ValidadorNif.normalizar(nif);
    }

    /** Convierte cadenas vacías en null para no guardar textos vacíos. */
    private String vacioANull(String texto) {
        return (texto == null || texto.isBlank()) ? null : texto.trim();
    }
}
