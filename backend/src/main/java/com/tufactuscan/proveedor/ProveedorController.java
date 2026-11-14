package com.tufactuscan.proveedor;

import com.tufactuscan.proveedor.dto.ProveedorRequest;
import com.tufactuscan.proveedor.dto.ProveedorResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Endpoints de proveedores ({@code /api/proveedores}).
 *
 * <p>Uso: cualquier usuario autenticado puede consultarlos, crearlos y
 * editarlos (un empleado necesita dar de alta un proveedor nuevo al escanear).
 * Borrar es exclusivo del ADMIN.</p>
 */
@RestController
@RequestMapping("/api/proveedores")
public class ProveedorController {

    private final ProveedorService servicio;

    public ProveedorController(ProveedorService servicio) {
        this.servicio = servicio;
    }

    /** GET /api/proveedores?q=texto: lista o busca por nombre/NIF. */
    @GetMapping
    public List<ProveedorResponse> listar(@RequestParam(name = "q", required = false) String texto) {
        return servicio.listar(texto);
    }

    /** GET /api/proveedores/{id}: detalle. */
    @GetMapping("/{id}")
    public ProveedorResponse obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    /** GET /api/proveedores/nif/{nif}: busca por NIF (autoasignación tras el OCR). */
    @GetMapping("/nif/{nif}")
    public ProveedorResponse obtenerPorNif(@PathVariable String nif) {
        return servicio.obtenerPorNif(nif);
    }

    /** POST /api/proveedores: crea un proveedor (201 Created). */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProveedorResponse crear(@Valid @RequestBody ProveedorRequest datos) {
        return servicio.crear(datos);
    }

    /** PUT /api/proveedores/{id}: edita un proveedor. */
    @PutMapping("/{id}")
    public ProveedorResponse actualizar(@PathVariable Long id, @Valid @RequestBody ProveedorRequest datos) {
        return servicio.actualizar(id, datos);
    }

    /** DELETE /api/proveedores/{id}: borra un proveedor (solo ADMIN, 204 No Content). */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void borrar(@PathVariable Long id) {
        servicio.borrar(id);
    }
}
