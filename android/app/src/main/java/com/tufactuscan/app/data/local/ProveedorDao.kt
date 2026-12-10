package com.tufactuscan.app.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Consultas de proveedores y de los metadatos de la copia local.
 *
 * Uso: ProveedorRepository busca aquí el proveedor por NIF antes de
 * preguntar al servidor (así funciona sin conexión). DocumentoRepository
 * guarda aquí la fecha de la última descarga y el dueño de la copia. La
 * pantalla «Proveedores» observa aquí la lista (funciona sin conexión).
 */
@Dao
abstract class ProveedorDao {

    @Query("SELECT * FROM proveedor WHERE nif = :nif LIMIT 1")
    abstract suspend fun porNif(nif: String): ProveedorEntity?

    /**
     * Proveedores cuyo nombre o NIF contienen [texto] (vacío = todos), por
     * nombre. Es un Flow: la lista se actualiza sola al crear, editar, borrar
     * o sincronizar.
     */
    @Query(
        "SELECT * FROM proveedor WHERE :texto = '' OR nombre LIKE '%' || :texto || '%' OR nif LIKE '%' || :texto || '%' " +
            "ORDER BY nombre COLLATE NOCASE"
    )
    abstract fun observar(texto: String): Flow<List<ProveedorEntity>>

    @Upsert
    abstract suspend fun guardar(proveedores: List<ProveedorEntity>)

    @Query("DELETE FROM proveedor WHERE id = :id")
    abstract suspend fun borrar(id: Long)

    @Query("DELETE FROM proveedor")
    abstract suspend fun borrarTodos()

    /** Sustituye la lista entera por la que envía el servidor. */
    @Transaction
    open suspend fun reemplazar(proveedores: List<ProveedorEntity>) {
        borrarTodos()
        guardar(proveedores)
    }

    // ---- metadatos ----

    @Query("SELECT valor FROM metadato WHERE clave = :clave")
    abstract suspend fun metadato(clave: String): String?

    @Upsert
    abstract suspend fun guardarMetadato(metadato: MetadatoEntity)

    @Query("DELETE FROM metadato WHERE clave = :clave")
    abstract suspend fun borrarMetadato(clave: String)
}
