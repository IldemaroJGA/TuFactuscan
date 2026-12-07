package com.tufactuscan.app.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.math.BigDecimal

/**
 * Tablas de la base de datos local (Room).
 *
 * Uso: son la copia del servidor que hay en el móvil. Las pantallas leen
 * siempre de aquí, así que la app funciona igual con conexión y sin ella.
 * La identidad de un documento es su [DocumentoEntity.uuid], que genera el
 * móvil al guardarlo: así existe antes de llegar al servidor (cuando aún no
 * tiene id del servidor).
 */

/** Estado de envío de un documento. */
object EstadoSync {
    /** Igual que en el servidor. */
    const val SINCRONIZADO = "SINCRONIZADO"
    /** Guardado en el móvil y pendiente de enviar. */
    const val PENDIENTE = "PENDIENTE"
    /** El servidor lo rechazó (el motivo va en mensajeSync). */
    const val ERROR = "ERROR"
}

/** Factura o albarán. */
@Entity(
    tableName = "documento",
    indices = [Index("idServidor"), Index("facturaId"), Index("estadoSync")]
)
data class DocumentoEntity(
    @PrimaryKey val uuid: String,
    val idServidor: Long?,               // null mientras no se haya enviado
    val tipo: String,                    // FACTURA o ALBARAN
    val numero: String?,
    val fechaEmision: String?,           // ISO: 2026-11-02
    val baseImponible: BigDecimal?,
    val cuotaIva: BigDecimal?,
    val total: BigDecimal?,
    val estado: String,                  // PENDIENTE, REVISADO o PAGADO (estado del documento)
    val proveedorId: Long?,
    val proveedorNombre: String?,
    val proveedorNif: String?,
    val facturaId: Long?,                // id del servidor de la factura (si es un albarán vinculado)
    val facturaNumero: String?,
    val textoOcr: String?,
    val observaciones: String?,
    val usuarioId: Long?,
    val usuarioNombre: String?,
    val creadoEn: String?,
    val actualizadoEn: String?,
    val modificadoEn: Long,              // milisegundos UTC del último cambio (gana el más reciente)
    val eliminado: Boolean = false,
    val estadoSync: String = EstadoSync.SINCRONIZADO,
    val mensajeSync: String? = null
)

/** Línea de detalle de un documento. Se borra con su documento. */
@Entity(
    tableName = "linea",
    foreignKeys = [ForeignKey(entity = DocumentoEntity::class, parentColumns = ["uuid"], childColumns = ["documentoUuid"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("documentoUuid")]
)
data class LineaEntity(
    @PrimaryKey(autoGenerate = true) val idLocal: Long = 0,
    val documentoUuid: String,
    val idServidor: Long?,
    val orden: Int,
    val descripcion: String?,
    val cantidad: BigDecimal?,
    val precioUnitario: BigDecimal?,
    val ivaPorcentaje: BigDecimal?,
    val importe: BigDecimal?
)

/** Imagen escaneada o PDF de un documento. Se borra con su documento. */
@Entity(
    tableName = "fichero",
    foreignKeys = [ForeignKey(entity = DocumentoEntity::class, parentColumns = ["uuid"], childColumns = ["documentoUuid"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("documentoUuid")]
)
data class FicheroEntity(
    @PrimaryKey(autoGenerate = true) val idLocal: Long = 0,
    val documentoUuid: String,
    val idServidor: Long?,               // null mientras no se haya subido
    val pagina: Int,
    val tipoMime: String?,
    val tamanoBytes: Long,
    val pdf: Boolean,
    val rutaLocal: String?,              // ruta en la memoria interna de la app (null si solo está en el servidor)
    val subido: Boolean
)

/** Proveedor de la empresa (copia de la lista del servidor). */
@Entity(tableName = "proveedor", indices = [Index("nif")])
data class ProveedorEntity(
    @PrimaryKey val id: Long,
    val nombre: String,
    val nif: String?,
    val email: String?,
    val telefono: String?,
    val direccion: String?
)

/** Pares clave-valor: fecha de la última sincronización, dueño de la copia local... */
@Entity(tableName = "metadato")
data class MetadatoEntity(
    @PrimaryKey val clave: String,
    val valor: String
)

/** Documento con su número de albaranes vinculados (para el listado). */
data class DocumentoConAlbaranes(
    @Embedded val documento: DocumentoEntity,
    val numAlbaranes: Int
)

/** Documento con sus líneas y ficheros (para el detalle). */
data class DocumentoCompleto(
    @Embedded val documento: DocumentoEntity,
    @Relation(parentColumn = "uuid", entityColumn = "documentoUuid")
    val lineas: List<LineaEntity>,
    @Relation(parentColumn = "uuid", entityColumn = "documentoUuid")
    val ficheros: List<FicheroEntity>
)

/** Datos mínimos de cada documento para calcular el resumen del listado. */
data class FilaResumen(
    val tipo: String,
    val estado: String,
    val total: BigDecimal?,
    val fechaEmision: String?,
    val facturaId: Long?,
    val estadoSync: String
)
