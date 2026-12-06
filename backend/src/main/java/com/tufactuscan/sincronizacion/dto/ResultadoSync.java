package com.tufactuscan.sincronizacion.dto;

import java.time.LocalDateTime;

/**
 * Resultado de sincronizar un documento.
 *
 * <p>Uso: la app lo lee para saber qué hacer con su copia local:</p>
 * <ul>
 *   <li>CREADO / ACTUALIZADO / ELIMINADO: ya está en el servidor; deja de estar pendiente.</li>
 *   <li>DESCARTADO: el servidor tenía una versión más reciente; la app la descarga en la siguiente consulta de cambios.</li>
 *   <li>RECHAZADO: no se ha podido guardar ({@code mensaje} dice por qué); sigue pendiente para que el usuario lo corrija.</li>
 * </ul>
 */
public record ResultadoSync(String uuid, Long id, Estado resultado, String mensaje, LocalDateTime actualizadoEn) {

    public enum Estado { CREADO, ACTUALIZADO, ELIMINADO, DESCARTADO, RECHAZADO }

    public static ResultadoSync rechazado(String uuid, String mensaje) {
        return new ResultadoSync(uuid, null, Estado.RECHAZADO, mensaje, null);
    }
}
