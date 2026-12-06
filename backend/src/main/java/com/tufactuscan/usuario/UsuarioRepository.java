package com.tufactuscan.usuario;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Acceso a datos de la tabla {@code usuario}.
 *
 * <p>Uso: el login buscará al usuario por email; la gestión de usuarios
 * (solo ADMIN) listará los de su empresa.</p>
 */
public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    /** Busca un usuario por email (para iniciar sesión). */
    Optional<Usuario> findByEmail(String email);

    /** Comprueba si ya existe un email (para no duplicar al dar de alta). */
    boolean existsByEmail(String email);

    /** Lista los usuarios de una empresa, ordenados por nombre. */
    List<Usuario> findByEmpresaIdOrderByNombreAsc(Long empresaId);

    /**
     * Lee solo el campo "activo" de un usuario (consulta ligera, sin cargar
     * el usuario entero). La usa el filtro que corta a los usuarios desactivados.
     */
    @Query("select u.activo from Usuario u where u.id = :id")
    Optional<Boolean> findActivoById(@Param("id") Long id);
}
