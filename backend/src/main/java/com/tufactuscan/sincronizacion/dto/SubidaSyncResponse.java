package com.tufactuscan.sincronizacion.dto;

import java.util.List;

/**
 * Respuesta de {@code POST /api/sync/subir}: un resultado por documento, en el
 * mismo orden en que se enviaron, y cuántos ha aceptado y rechazado.
 */
public record SubidaSyncResponse(int aceptados, int rechazados, List<ResultadoSync> resultados) {

    public static SubidaSyncResponse de(List<ResultadoSync> resultados) {
        int rechazados = (int) resultados.stream().filter(r -> r.resultado() == ResultadoSync.Estado.RECHAZADO).count();
        return new SubidaSyncResponse(resultados.size() - rechazados, rechazados, resultados);
    }
}
