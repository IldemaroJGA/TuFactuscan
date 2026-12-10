package com.tufactuscan.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/**
 * Consultas de documentos en la base de datos local.
 *
 * Uso: lo usa DocumentoRepository. Las funciones que devuelven Flow se
 * actualizan solas cada vez que cambia la tabla, así la lista de la pantalla
 * se refresca sin tener que volver a pedirla.
 */
@Dao
abstract class DocumentoDao {

    /**
     * Listado con filtros (todos opcionales). Busca el texto en el número y
     * en el nombre del proveedor. Los borrados no aparecen.
     */
    @Query(
        """
        SELECT d.*,
               (SELECT COUNT(*) FROM documento a
                 WHERE d.idServidor IS NOT NULL AND a.facturaId = d.idServidor AND a.eliminado = 0) AS numAlbaranes
          FROM documento d
         WHERE d.eliminado = 0
           AND (:tipo IS NULL OR d.tipo = :tipo)
           AND (:estado IS NULL OR d.estado = :estado)
           AND (:texto IS NULL OR d.numero LIKE '%' || :texto || '%' OR d.proveedorNombre LIKE '%' || :texto || '%')
         ORDER BY d.fechaEmision DESC, d.modificadoEn DESC
        """
    )
    abstract fun observarListado(tipo: String?, estado: String?, texto: String?): Flow<List<DocumentoConAlbaranes>>

    /** Documento completo (con líneas y ficheros) por su uuid. */
    @Transaction
    @Query("SELECT * FROM documento WHERE uuid = :uuid")
    abstract fun observarCompleto(uuid: String): Flow<DocumentoCompleto?>

    /** Albaranes vinculados a una factura (por el id del servidor de la factura). */
    @Query("SELECT * FROM documento WHERE facturaId = :facturaId AND eliminado = 0 ORDER BY fechaEmision")
    abstract fun observarAlbaranes(facturaId: Long): Flow<List<DocumentoEntity>>

    /**
     * Albaranes que se pueden vincular a una factura de [proveedorId]: del
     * mismo proveedor, sin factura y ya enviados al servidor (tienen id y no
     * tienen cambios pendientes).
     */
    @Query(
        """
        SELECT * FROM documento
         WHERE tipo = 'ALBARAN' AND eliminado = 0 AND facturaId IS NULL
           AND idServidor IS NOT NULL AND estadoSync = 'SINCRONIZADO' AND proveedorId = :proveedorId
         ORDER BY fechaEmision, numero
        """
    )
    abstract suspend fun albaranesSinFactura(proveedorId: Long): List<DocumentoEntity>

    /** Anota en la copia local que estos albaranes (ids del servidor) están en la factura. */
    @Query("UPDATE documento SET facturaId = :facturaId, facturaNumero = :facturaNumero WHERE idServidor IN (:albaranIds)")
    abstract suspend fun vincularAFactura(albaranIds: List<Long>, facturaId: Long, facturaNumero: String?)

    /** Anota en la copia local que el albarán ya no está en ninguna factura. */
    @Query("UPDATE documento SET facturaId = NULL, facturaNumero = NULL WHERE idServidor = :albaranId")
    abstract suspend fun quitarDeFactura(albaranId: Long)

    /** Lo necesario para el resumen del listado (todos los documentos activos, sin filtros). */
    @Query("SELECT tipo, estado, total, fechaEmision, facturaId, estadoSync FROM documento WHERE eliminado = 0")
    abstract fun observarParaResumen(): Flow<List<FilaResumen>>

    /** Número de documentos sin enviar (pendientes o con error). */
    @Query("SELECT COUNT(*) FROM documento WHERE estadoSync != 'SINCRONIZADO'")
    abstract fun observarSinEnviar(): Flow<Int>

    @Query("SELECT * FROM documento WHERE uuid = :uuid")
    abstract suspend fun porUuid(uuid: String): DocumentoEntity?

    // ---- sincronización ----

    /** Documentos guardados en el móvil pendientes de enviar, del más antiguo al más reciente. */
    @Query("SELECT * FROM documento WHERE estadoSync = 'PENDIENTE' ORDER BY modificadoEn")
    abstract suspend fun pendientesDeEnviar(): List<DocumentoEntity>

    @Query("SELECT * FROM linea WHERE documentoUuid = :uuid ORDER BY orden")
    abstract suspend fun lineas(uuid: String): List<LineaEntity>

    /** Anota el resultado del envío. Si el servidor no devuelve id, se conserva el que hubiera. */
    @Query("UPDATE documento SET idServidor = COALESCE(:idServidor, idServidor), estadoSync = :estadoSync, mensajeSync = :mensaje WHERE uuid = :uuid")
    abstract suspend fun marcarEnvio(uuid: String, idServidor: Long?, estadoSync: String, mensaje: String?)

    /** Fotos y PDF por subir de documentos que ya están en el servidor (ya tienen id). */
    @Query(
        """
        SELECT f.* FROM fichero f JOIN documento d ON d.uuid = f.documentoUuid
         WHERE f.subido = 0 AND d.idServidor IS NOT NULL
         ORDER BY f.documentoUuid, f.pagina
        """
    )
    abstract suspend fun ficherosSinSubir(): List<FicheroEntity>

    /** Anota dónde se ha guardado en el dispositivo un fichero descargado del servidor. */
    @Query("UPDATE fichero SET rutaLocal = :ruta WHERE idServidor = :idServidor")
    abstract suspend fun actualizarRutaFichero(idServidor: Long, ruta: String)

    @Query("UPDATE fichero SET subido = 1, idServidor = :idServidor WHERE idLocal = :idLocal")
    abstract suspend fun marcarFicheroSubido(idLocal: Long, idServidor: Long?)

    @Query("SELECT COUNT(*) FROM documento WHERE estadoSync != 'SINCRONIZADO'")
    abstract suspend fun contarSinEnviar(): Int

    @Upsert
    abstract suspend fun guardar(documento: DocumentoEntity)

    @Query("DELETE FROM documento WHERE uuid = :uuid")
    abstract suspend fun borrar(uuid: String)

    @Query("DELETE FROM linea WHERE documentoUuid = :uuid")
    abstract suspend fun borrarLineas(uuid: String)

    @Insert
    abstract suspend fun insertarLineas(lineas: List<LineaEntity>)

    @Query("SELECT * FROM fichero WHERE documentoUuid = :uuid")
    abstract suspend fun ficheros(uuid: String): List<FicheroEntity>

    @Query("DELETE FROM fichero WHERE documentoUuid = :uuid")
    abstract suspend fun borrarFicheros(uuid: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertarFicheros(ficheros: List<FicheroEntity>)

    /** Guarda un documento con todas sus líneas y ficheros en una sola transacción. */
    @Transaction
    open suspend fun guardarCompleto(documento: DocumentoEntity, lineas: List<LineaEntity>, ficheros: List<FicheroEntity>) {
        guardar(documento)
        borrarLineas(documento.uuid)
        if (lineas.isNotEmpty()) insertarLineas(lineas)
        borrarFicheros(documento.uuid)
        if (ficheros.isNotEmpty()) insertarFicheros(ficheros)
    }
}
