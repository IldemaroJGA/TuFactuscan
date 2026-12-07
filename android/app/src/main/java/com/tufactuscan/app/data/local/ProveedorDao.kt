package com.tufactuscan.app.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert

/**
 * Consultas de proveedores y de los metadatos de la copia local.
 *
 * Uso: ProveedorRepository busca aquí el proveedor por NIF antes de
 * preguntar al servidor (así funciona sin conexión). DocumentoRepository
 * guarda aquí la fecha de la última descarga y el dueño de la copia.
 */
@Dao
abstract class ProveedorDao {

    @Query("SELECT * FROM proveedor WHERE nif = :nif LIMIT 1")
    abstract suspend fun porNif(nif: String): ProveedorEntity?

    @Upsert
    abstract suspend fun guardar(proveedores: List<ProveedorEntity>)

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
