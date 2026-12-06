package com.tufactuscan.app.escaner

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState

/**
 * Prepara el selector de archivos para «Subir PDF» y devuelve la función que lo abre.
 *
 * Uso (dentro de un @Composable):
 *   val subirPdf = rememberSelectorPdf { captura -> ... }
 *   Button(onClick = subirPdf) { Text("Subir PDF") }
 *
 * Usa el selector del sistema (Storage Access Framework): el usuario elige
 * el PDF de Descargas, Drive, etc. y la app no necesita permisos de almacenamiento.
 */
@Composable
fun rememberSelectorPdf(onCaptura: (Captura) -> Unit): () -> Unit {
    val alElegir by rememberUpdatedState(onCaptura)
    val lanzador = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) alElegir(Captura(Origen.PDF, pdf = uri))   // null = el usuario canceló
    }
    return { lanzador.launch(arrayOf("application/pdf")) }
}

/**
 * Convierte páginas de un PDF en imágenes, para verlas y pasarles el OCR.
 *
 * Uso: LectorPdf.paginas(context, uri) -> lista de Bitmap (como mucho [maxPaginas]).
 * Usa PdfRenderer, incluido en Android, sin librerías externas. Lanza una
 * excepción si el PDF está dañado o protegido con contraseña.
 */
object LectorPdf {

    fun paginas(context: Context, uri: Uri, maxPaginas: Int = 5, anchoPx: Int = 1700): List<Bitmap> {
        val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IllegalStateException("No se puede abrir el PDF")
        return descriptor.use { fd ->
            PdfRenderer(fd).use { renderer ->
                (0 until minOf(renderer.pageCount, maxPaginas)).map { i ->
                    renderer.openPage(i).use { pagina ->
                        val escala = anchoPx.toFloat() / pagina.width
                        val imagen = Bitmap.createBitmap(anchoPx, (pagina.height * escala).toInt(), Bitmap.Config.ARGB_8888)
                        imagen.eraseColor(Color.WHITE)   // fondo blanco: el PDF puede ser transparente
                        pagina.render(imagen, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        imagen
                    }
                }
            }
        }
    }
}
