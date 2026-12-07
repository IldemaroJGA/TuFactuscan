package com.tufactuscan.empresa.dto;

import com.tufactuscan.empresa.Empresa;
import com.tufactuscan.empresa.EmpresaDatosFiscales;
import com.tufactuscan.empresa.FormaJuridica;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Datos de la empresa para la pantalla «Datos de la empresa» (solo administrador).
 *
 * <p>Uso: respuesta de {@code GET /api/empresa} y de los cambios. Lleva los
 * datos vigentes, los de contacto y el historial fiscal completo (de la versión
 * más reciente a la más antigua; puede haber una versión con fecha futura que
 * todavía no está en vigor).</p>
 */
public record EmpresaResponse(
        Long id,
        String nif,
        FormaJuridica formaJuridica,
        String razonSocial,
        String nombreComercial,
        String direccion,
        String codigoPostal,
        String municipio,
        String provincia,
        String email,
        String telefono,
        LocalDateTime creadoEn,
        List<DatosFiscalesResponse> historial) {

    /** Convierte la empresa y su historial en DTO. */
    public static EmpresaResponse desde(Empresa e, List<EmpresaDatosFiscales> versiones) {
        return new EmpresaResponse(
                e.getId(), e.getNif(), e.getFormaJuridica(), e.getNombre(), e.getNombreComercial(),
                e.getDireccion(), e.getCodigoPostal(), e.getMunicipio(), e.getProvincia(),
                e.getEmail(), e.getTelefono(), e.getCreadoEn(),
                versiones.stream().map(DatosFiscalesResponse::desde).toList());
    }
}
