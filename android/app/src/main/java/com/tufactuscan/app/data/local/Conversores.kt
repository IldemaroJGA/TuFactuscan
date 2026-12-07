package com.tufactuscan.app.data.local

import androidx.room.TypeConverter
import java.math.BigDecimal

/**
 * Conversores de tipos para Room.
 *
 * Uso: Room los aplica solo (están registrados en [BaseDatosLocal]).
 * Los importes se guardan como texto ("605.00") y no como número decimal,
 * porque SQLite guardaría un Double y se podrían perder céntimos.
 */
class Conversores {

    @TypeConverter
    fun desdeBigDecimal(valor: BigDecimal?): String? = valor?.toPlainString()

    @TypeConverter
    fun aBigDecimal(texto: String?): BigDecimal? = texto?.let { BigDecimal(it) }
}
