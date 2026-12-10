package com.tufactuscan.app.data.local

import android.content.Context
import android.net.Uri
import com.tufactuscan.app.escaner.Captura
import com.tufactuscan.app.escaner.Origen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Guarda en la memoria interna de la app las páginas escaneadas o el PDF
 * de cada documento.
 *
 * Por qué: el escáner deja las imágenes en una carpeta temporal que Android
 * puede vaciar en cualquier momento, y el PDF elegido es del usuario (puede
 * moverlo o borrarlo). Para poder enviarlos más tarde, cuando haya
 * conexión, se copian a files/documentos/<uuid>/, que solo ve esta app y
 * que se borra al desinstalarla o al cerrar sesión.
 *
 * Uso: [copiar] al guardar un documento; [borrar] al quitarlo del móvil.
 */
class AlmacenFicheros(context: Context) {

    private val contexto = context.applicationContext
    private val carpetaBase = File(contexto.filesDir, "documentos")

    /** Carpeta de un documento. */
    private fun carpeta(uuid: String) = File(carpetaBase, uuid)

    /**
     * Copia lo capturado y devuelve una fila de la tabla `fichero` por cada
     * página (o una sola si es un PDF), marcadas como pendientes de subir.
     */
    suspend fun copiar(uuid: String, captura: Captura): List<FicheroEntity> = withContext(Dispatchers.IO) {
        val destino = carpeta(uuid).apply { mkdirs() }
        when (captura.origen) {
            Origen.PDF -> {
                val pdf = File(destino, "documento.pdf")
                copiarUri(requireNotNull(captura.pdf) { "Falta el PDF" }, pdf)
                listOf(fila(uuid, pagina = 1, fichero = pdf, tipoMime = "application/pdf", esPdf = true))
            }
            Origen.ESCANER -> captura.paginas.mapIndexed { i, uri ->
                val imagen = File(destino, "p${i + 1}.jpg")
                copiarUri(uri, imagen)
                fila(uuid, pagina = i + 1, fichero = imagen, tipoMime = "image/jpeg", esPdf = false)
            }
        }
    }

    /**
     * Guarda un fichero descargado del servidor (para verlo después sin
     * conexión) y devuelve dónde ha quedado.
     */
    suspend fun guardarDescarga(uuid: String, pagina: Int, esPdf: Boolean, contenido: java.io.InputStream): File =
        withContext(Dispatchers.IO) {
            val destino = File(carpeta(uuid).apply { mkdirs() }, if (esPdf) "servidor.pdf" else "s$pagina.jpg")
            contenido.use { e -> destino.outputStream().use { s -> e.copyTo(s) } }
            destino
        }

    /** Borra los ficheros de un documento. */
    suspend fun borrar(uuid: String) = withContext(Dispatchers.IO) { carpeta(uuid).deleteRecursively() }

    /** Borra los ficheros de todos los documentos (al cerrar sesión). */
    suspend fun borrarTodo() = withContext(Dispatchers.IO) { carpetaBase.deleteRecursively() }

    private fun copiarUri(origen: Uri, destino: File) {
        val entrada = contexto.contentResolver.openInputStream(origen)
            ?: error("No se ha podido leer el fichero capturado")
        entrada.use { e -> destino.outputStream().use { s -> e.copyTo(s) } }
    }

    private fun fila(uuid: String, pagina: Int, fichero: File, tipoMime: String, esPdf: Boolean) = FicheroEntity(
        documentoUuid = uuid, idServidor = null, pagina = pagina, tipoMime = tipoMime,
        tamanoBytes = fichero.length(), pdf = esPdf, rutaLocal = fichero.absolutePath, subido = false
    )
}
