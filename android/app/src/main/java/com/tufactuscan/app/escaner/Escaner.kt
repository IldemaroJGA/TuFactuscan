package com.tufactuscan.app.escaner

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult

/** De dónde viene el documento que se va a revisar. */
enum class Origen { ESCANER, PDF }

/**
 * Lo que se ha capturado y hay que revisar.
 * - Escáner: [paginas] con la imagen JPEG de cada página.
 * - PDF: [pdf] con el archivo elegido por el usuario.
 */
data class Captura(
    val origen: Origen,
    val paginas: List<Uri> = emptyList(),
    val pdf: Uri? = null
)

/** Máximo de páginas por documento (una factura rara vez tiene más). */
private const val MAX_PAGINAS = 5

/**
 * Prepara el escáner de documentos de Google (ML Kit) y devuelve la función que lo abre.
 *
 * Uso (dentro de un @Composable):
 *   val escanear = rememberEscaner(onCaptura = { ... }, onError = { mensaje -> ... })
 *   Button(onClick = escanear) { Text("Escanear") }
 *
 * El escáner es una pantalla de Google Play Services: detecta los bordes,
 * endereza y recorta la hoja, y deja importar una foto de la galería. No
 * necesita el permiso de cámara porque la cámara la usa Play Services.
 */
@Composable
fun rememberEscaner(onCaptura: (Captura) -> Unit, onError: (String) -> Unit): () -> Unit {
    val context = LocalContext.current
    val alCapturar by rememberUpdatedState(onCaptura)
    val alFallar by rememberUpdatedState(onError)

    val lanzador = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { resultado ->
        if (resultado.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult  // el usuario canceló
        val escaneo = GmsDocumentScanningResult.fromActivityResultIntent(resultado.data)
        val paginas = escaneo?.pages?.map { it.imageUri }.orEmpty()
        if (paginas.isEmpty()) alFallar("No se ha recibido ninguna página escaneada")
        else alCapturar(Captura(Origen.ESCANER, paginas = paginas))
    }

    return {
        val actividad = context.buscarActividad()
        if (actividad == null) {
            alFallar("No se puede abrir el escáner desde esta pantalla")
        } else {
            val opciones = GmsDocumentScannerOptions.Builder()
                .setGalleryImportAllowed(true)
                .setPageLimit(MAX_PAGINAS)
                .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG)
                .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                .build()
            GmsDocumentScanning.getClient(opciones)
                .getStartScanIntent(actividad)
                .addOnSuccessListener { intent -> lanzador.launch(IntentSenderRequest.Builder(intent).build()) }
                .addOnFailureListener { e ->
                    alFallar("No se ha podido abrir el escáner. Comprueba que el dispositivo tiene Google Play Services. (${e.message})")
                }
        }
    }
}

/**
 * Carga una página escaneada reduciéndola a [ladoMaximo] píxeles, suficiente
 * para el OCR y para verla en pantalla sin gastar demasiada memoria.
 * Uso: cargarImagen(context, uri) -> Bitmap, o null si no se puede leer.
 */
fun cargarImagen(context: Context, uri: Uri, ladoMaximo: Int = 2000): Bitmap? {
    val resolver = context.contentResolver
    // 1.ª lectura: solo las medidas, para calcular cuánto reducir
    val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, medidas) } ?: return null
    var reduccion = 1
    while (maxOf(medidas.outWidth, medidas.outHeight) / (reduccion * 2) >= ladoMaximo) reduccion *= 2
    // 2.ª lectura: la imagen ya reducida
    val opciones = BitmapFactory.Options().apply { inSampleSize = reduccion }
    return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opciones) }
}

/** Busca la Activity que hay detrás de un Context de Compose. */
private fun Context.buscarActividad(): Activity? {
    var actual: Context = this
    while (actual is ContextWrapper) {
        if (actual is Activity) return actual
        actual = actual.baseContext
    }
    return null
}
