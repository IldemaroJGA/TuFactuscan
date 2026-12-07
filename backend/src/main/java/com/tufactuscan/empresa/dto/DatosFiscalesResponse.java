package com.tufactuscan.empresa.dto;

import com.tufactuscan.empresa.EmpresaDatosFiscales;
import com.tufactuscan.empresa.FormaJuridica;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Una versión de los datos fiscales de la empresa, tal como la devuelve la API.
 *
 * <p>Uso: la app guarda la lista de versiones y, para comprobar una factura,
 * elige la vigente en su fecha de emisión (la de {@code validoDesde} más
 * reciente que no pase de esa fecha). {@code usuario} es el nombre de quien
 * hizo el cambio, o null si la versión se creó automáticamente.</p>
 */
public record DatosFiscalesResponse(
        Long id,
        String razonSocial,
        FormaJuridica formaJuridica,
        String direccion,
        String codigoPostal,
        String municipio,
        String provincia,
        LocalDate validoDesde,
        String motivo,
        String usuario,
        LocalDateTime creadoEn) {

    /** Convierte la entidad en DTO. Debe llamarse dentro de una transacción (usuario es LAZY). */
    public static DatosFiscalesResponse desde(EmpresaDatosFiscales v) {
        return new DatosFiscalesResponse(
                v.getId(), v.getNombre(), v.getFormaJuridica(), v.getDireccion(),
                v.getCodigoPostal(), v.getMunicipio(), v.getProvincia(),
                v.getValidoDesde(), v.getMotivo(),
                v.getUsuario() == null ? null : v.getUsuario().getNombreCompleto(),
                v.getCreadoEn());
    }
}
