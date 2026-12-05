package com.tufactuscan.app.data.repositorio

import com.tufactuscan.app.data.remote.TuFactuScanApi
import com.tufactuscan.app.data.remote.dto.DocumentoDetalleDto
import com.tufactuscan.app.data.remote.dto.DocumentoResumenDto
import com.tufactuscan.app.data.remote.dto.EstadoRequestDto
import com.tufactuscan.app.data.remote.esSesionCaducada
import com.tufactuscan.app.data.remote.mensajeDeError

/**
 * Acceso a los documentos (facturas y albaranes).
 *
 * Uso: lo llaman DocumentosViewModel (listado) y DetalleViewModel (detalle). En el bloque A1 lee directamente del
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

    /** Descarga un documento completo para la pantalla de detalle. */
    suspend fun detalle(id: Long): Resultado<DocumentoDetalleDto> = try {
        Resultado.Ok(api.documento(id))
    } catch (e: Exception) {
        Resultado.Error(mensajeDeError(e), sesionCaducada = esSesionCaducada(e))
    }

    /** Cambia el estado del documento y devuelve el documento ya actualizado. */
    suspend fun cambiarEstado(id: Long, estado: String): Resultado<DocumentoDetalleDto> = try {
        Resultado.Ok(api.cambiarEstado(id, EstadoRequestDto(estado)))
    } catch (e: Exception) {
        Resultado.Error(mensajeDeError(e), sesionCaducada = esSesionCaducada(e))
    }
}
