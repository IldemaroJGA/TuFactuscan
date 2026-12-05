package com.tufactuscan.app.data.repositorio

import com.tufactuscan.app.data.remote.TuFactuScanApi
import com.tufactuscan.app.data.remote.dto.DocumentoResumenDto
import com.tufactuscan.app.data.remote.esSesionCaducada
import com.tufactuscan.app.data.remote.mensajeDeError

/**
 * Acceso a los documentos (facturas y albaranes).
 *
 * Uso: lo llama DocumentosViewModel. En el bloque A1 lee directamente del
 * servidor; en el bloque A2 añadirá la base de datos local (Room) para
 * que el listado funcione también sin conexión.
 */
class DocumentoRepository(private val api: TuFactuScanApi) {

    /** Descarga el listado aplicando los filtros opcionales. */
    suspend fun listar(tipo: String? = null, estado: String? = null, texto: String? = null)
            : Resultado<List<DocumentoResumenDto>> = try {
        val pagina = api.documentos(tipo = tipo, estado = estado, texto = texto?.takeIf { it.isNotBlank() })
        Resultado.Ok(pagina.contenido)
    } catch (e: Exception) {
        Resultado.Error(mensajeDeError(e), sesionCaducada = esSesionCaducada(e))
    }
}
