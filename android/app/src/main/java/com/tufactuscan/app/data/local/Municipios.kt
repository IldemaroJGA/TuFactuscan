package com.tufactuscan.app.data.local

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.Normalizer

/** Un municipio de la lista oficial del INE, con su provincia. */
data class Municipio(val codigoIne: String, val nombre: String, val provincia: String)

/**
 * Lista oficial de municipios de España (INE, relación a 1 de enero de 2026)
 * para sugerir el municipio mientras se escribe en el registro.
 *
 * Uso: buscar("maja") -> [Majadahonda (Madrid), Majadas (Cáceres)...].
 * La lista va dentro de la app (assets/municipios.csv, unos 230 KB): no
 * necesita conexión ni tablas en la base de datos. Se lee la primera vez que
 * se busca. Cómo se genera y se actualiza: docs/fase3/municipios.md.
 */
class Municipios(context: Context) {

    private val contexto = context.applicationContext
    private val candado = Mutex()
    private var lista: List<Pair<String, Municipio>>? = null   // (nombre sin tildes en minúsculas, municipio)

    /**
     * Municipios cuyo nombre contiene [texto], sin distinguir tildes ni
     * mayúsculas. Primero los que empiezan por el texto. Máximo [maximo].
     */
    suspend fun buscar(texto: String, maximo: Int = 6): List<Municipio> {
        val buscado = simplificar(texto.trim())
        if (buscado.length < 2) return emptyList()
        val todos = cargar()
        val empiezan = todos.filter { it.first.startsWith(buscado) }
        val contienen = todos.filter { !it.first.startsWith(buscado) && it.first.contains(buscado) }
        return (empiezan + contienen).take(maximo).map { it.second }
    }

    /** Lee el CSV una sola vez (en segundo plano). Formato: codigo_ine;municipio;provincia */
    private suspend fun cargar(): List<Pair<String, Municipio>> = candado.withLock {
        lista ?: withContext(Dispatchers.IO) {
            contexto.assets.open("municipios.csv").bufferedReader(Charsets.UTF_8).useLines { lineas ->
                lineas.drop(1)   // cabecera
                    .mapNotNull { linea ->
                        val partes = linea.split(';')
                        if (partes.size != 3) null
                        else Municipio(partes[0], partes[1], partes[2]).let { simplificar(it.nombre) to it }
                    }
                    .toList()
            }
        }.also { lista = it }
    }

    companion object {
        /** "Ávila" -> "avila": quita tildes y pasa a minúsculas para comparar. */
        fun simplificar(texto: String): String =
            Normalizer.normalize(texto, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()
    }
}
