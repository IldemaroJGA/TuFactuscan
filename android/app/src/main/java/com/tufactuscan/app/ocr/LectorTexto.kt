package com.tufactuscan.app.ocr

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

/**
 * Reconocimiento de texto (OCR) con ML Kit, en el propio dispositivo.
 *
 * Uso: val lector = LectorTexto(); val texto = lector.leer(bitmap); ... lector.cerrar()
 * La imagen no sale de la tablet (no se envía a ningún servicio externo) y
 * funciona sin coste. El texto se devuelve ordenado por filas, como se
 * vería en el papel, para que ExtractorDatos encuentre "Total ... 605,00"
 * en la misma línea aunque ML Kit los detecte como bloques distintos.
 */
class LectorTexto {

    private val reconocedor = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    /** Lee el texto de una imagen. Se suspende hasta que ML Kit termina. */
    suspend fun leer(imagen: Bitmap): String {
        val resultado = suspendCancellableCoroutine<Text> { continuacion ->
            reconocedor.process(InputImage.fromBitmap(imagen, 0))
                .addOnSuccessListener { continuacion.resume(it) }
                .addOnFailureListener { continuacion.resumeWithException(it) }
        }
        return ordenarPorFilas(resultado)
    }

    /** Libera el modelo de OCR. Llamar cuando ya no se va a usar más. */
    fun cerrar() = reconocedor.close()

    /**
     * Junta en una misma fila las líneas que están a la misma altura y las
     * ordena de izquierda a derecha (separadas por tres espacios).
     */
    private fun ordenarPorFilas(texto: Text): String {
        val lineas = texto.textBlocks.flatMap { it.lines }.filter { it.boundingBox != null }
        val filas = mutableListOf<MutableList<Text.Line>>()
        for (linea in lineas.sortedBy { it.boundingBox!!.centerY() }) {
            val fila = filas.lastOrNull()
            val referencia = fila?.first()?.boundingBox
            val mismaAltura = referencia != null &&
                abs(linea.boundingBox!!.centerY() - referencia.centerY()) < referencia.height() * 0.6
            if (fila != null && mismaAltura) fila += linea else filas += mutableListOf(linea)
        }
        return filas.joinToString("\n") { fila ->
            fila.sortedBy { it.boundingBox!!.left }.joinToString("   ") { it.text }
        }
    }
}
