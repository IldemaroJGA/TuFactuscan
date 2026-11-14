package com.tufactuscan.comun.dto;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/**
 * Respuesta paginada común para todos los listados de la API.
 *
 * <p>Uso: {@code PaginaResponse.desde(pagina, DocumentoResumen::desde)}.
 * Se usa en lugar de devolver el {@link Page} de Spring directamente, para
 * que el JSON tenga siempre los mismos campos, en español y estables:</p>
 * <pre>
 * { "contenido": [...], "pagina": 0, "tamano": 20, "totalElementos": 6, "totalPaginas": 1 }
 * </pre>
 *
 * @param <T> tipo de los elementos de la lista
 */
public record PaginaResponse<T>(List<T> contenido, int pagina, int tamano,
                                long totalElementos, int totalPaginas) {

    /** Convierte una página de entidades en una página de DTOs. */
    public static <E, T> PaginaResponse<T> desde(Page<E> pagina, Function<E, T> conversor) {
        return new PaginaResponse<>(
                pagina.getContent().stream().map(conversor).toList(),
                pagina.getNumber(),
                pagina.getSize(),
                pagina.getTotalElements(),
                pagina.getTotalPages());
    }
}
