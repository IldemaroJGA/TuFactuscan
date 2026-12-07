package com.tufactuscan.empresa;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Acceso a datos de la tabla {@code empresa_datos_fiscales} (historial fiscal).
 *
 * <p>Uso: Spring Data genera las consultas a partir del nombre de los métodos.</p>
 */
public interface EmpresaDatosFiscalesRepository extends JpaRepository<EmpresaDatosFiscales, Long> {

    /**
     * Versiones de una empresa, de la más reciente a la más antigua.
     * Trae también el usuario que hizo cada cambio (para mostrar su nombre).
     */
    @EntityGraph(attributePaths = "usuario")
    List<EmpresaDatosFiscales> findByEmpresaIdOrderByValidoDesdeDesc(Long empresaId);
}
