package com.tufactuscan.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * Base de datos local de la app (SQLite gestionado por Room).
 *
 * Uso: se crea una sola vez en AppContainer con [crear]. Contiene la copia
 * de los documentos y proveedores de la empresa para poder consultar y
 * escanear sin conexión. Se borra al cerrar sesión.
 */
@Database(
    entities = [DocumentoEntity::class, LineaEntity::class, FicheroEntity::class,
        ProveedorEntity::class, MetadatoEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(Conversores::class)
abstract class BaseDatosLocal : RoomDatabase() {

    abstract fun documentos(): DocumentoDao
    abstract fun proveedores(): ProveedorDao

    companion object {
        /** Abre (o crea la primera vez) el fichero tufactuscan.db en la memoria interna de la app. */
        fun crear(context: Context): BaseDatosLocal =
            Room.databaseBuilder(context.applicationContext, BaseDatosLocal::class.java, "tufactuscan.db")
                .build()
    }
}
