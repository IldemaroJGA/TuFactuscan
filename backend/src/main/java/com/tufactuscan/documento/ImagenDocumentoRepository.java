package com.tufactuscan.documento;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Acceso a la tabla {@code imagen_documento} (ficheros de los documentos).
 *
 * <p>Uso: lo llama {@link FicheroService}. Las consultas filtran siempre por
 * la empresa del documento, para que nadie descargue ficheros de otra empresa.</p>
 */
public interface ImagenDocumentoRepository extends JpaRepository<ImagenDocumento, Long> {

    /** Fichero de un documento activo (no borrado) de la empresa indicada. */
    Optional<ImagenDocumento> findByIdAndDocumentoEmpresaIdAndDocumentoEliminadoFalse(Long id, Long empresaId);
}
