package com.tufactuscan.proveedor.dto;

import com.tufactuscan.proveedor.Proveedor;

/**
 * Datos de un proveedor que la API devuelve al cliente.
 *
 * <p>Uso: se construye con {@link #desde(Proveedor)}; nunca se expone la
 * entidad directamente.</p>
 */
public record ProveedorResponse(Long id, String nombre, String nif, String email,
                                String telefono, String direccion) {

    /** Convierte la entidad en DTO. */
    public static ProveedorResponse desde(Proveedor p) {
        return new ProveedorResponse(p.getId(), p.getNombre(), p.getNif(), p.getEmail(),
                p.getTelefono(), p.getDireccion());
    }
}
