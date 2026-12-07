package com.tufactuscan.app.data.sync

import com.tufactuscan.app.data.local.BaseDatosLocal
import com.tufactuscan.app.data.local.DocumentoEntity
import com.tufactuscan.app.data.local.EstadoSync
import com.tufactuscan.app.data.local.LineaEntity
import com.tufactuscan.app.data.remote.TuFactuScanApi
import com.tufactuscan.app.data.remote.dto.DocumentoRequestDto
import com.tufactuscan.app.data.remote.dto.DocumentoSyncDto
import com.tufactuscan.app.data.remote.dto.LineaRequestDto
import com.tufactuscan.app.data.remote.dto.ResultadoSyncDto
import com.tufactuscan.app.data.remote.dto.SubidaSyncRequestDto
import com.tufactuscan.app.data.remote.esSesionCaducada
import com.tufactuscan.app.data.remote.mensajeDeError
import com.tufactuscan.app.data.repositorio.DocumentoRepository
import com.tufactuscan.app.data.repositorio.Resultado
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.HttpException
import java.io.File
import java.io.IOException
import java.time.Instant

/** Cómo ha terminado una sincronización. */
sealed interface FinSync {
    /** Todo bien. Cuenta lo enviado, lo rechazado, los ficheros subidos y lo descargado. */
    data class Ok(val enviados: Int, val rechazados: Int, val ficheros: Int, val descargados: Int) : FinSync

    /**
     * Ha fallado. [temporal] = true si merece la pena reintentar más tarde
     * (sin conexión, servidor caído o 429); [sesionCaducada] = true si el
     * servidor ha rechazado el token (401).
     */
    data class Fallo(val mensaje: String, val temporal: Boolean, val sesionCaducada: Boolean) : FinSync
}

/**
 * Envía al servidor lo guardado en el móvil y descarga lo que han cambiado otros.
 *
 * Uso: [sincronizar] lo llaman la tarea en segundo plano (TrabajoSincronizar,
 * cuando hay red) y el botón ⟳ del listado. Hace tres pasos, en este orden:
 *  1. Datos: envía los documentos PENDIENTES en lotes de [TAMANO_LOTE] a
 *     POST /api/sync/subir y anota el resultado de cada uno:
 *     CREADO/ACTUALIZADO -> sincronizado (y guarda su id del servidor);
 *     DESCARTADO -> el servidor tenía una versión más reciente, que llega en el paso 3;
 *     RECHAZADO -> «Error al enviar» con el motivo.
 *  2. Ficheros: sube las páginas o el PDF de los documentos que ya tienen id.
 *  3. Descarga: GET /api/sync/cambios.
 * Un [Mutex] impide que dos sincronizaciones se pisen (la automática y la del botón).
 */
class Sincronizador(
    private val api: TuFactuScanApi,
    bd: BaseDatosLocal,
    private val documentos: DocumentoRepository
) {
    private val dao = bd.documentos()
    private val candado = Mutex()

    suspend fun sincronizar(): FinSync = candado.withLock {
        try {
            val (enviados, rechazados) = enviarDatos()
            val ficheros = subirFicheros()
            when (val descarga = documentos.descargarCambios()) {
                is Resultado.Ok -> FinSync.Ok(enviados, rechazados, ficheros, descarga.dato)
                is Resultado.Error -> FinSync.Fallo(descarga.mensaje, temporal = !descarga.sesionCaducada,
                    sesionCaducada = descarga.sesionCaducada)
            }
        } catch (e: Exception) {
            FinSync.Fallo(mensajeDeError(e), temporal = esTemporal(e), sesionCaducada = esSesionCaducada(e))
        }
    }

    // ------------------------------------------------------------ 1. datos

    /** Envía los pendientes por lotes. Devuelve (enviados, rechazados). */
    private suspend fun enviarDatos(): Pair<Int, Int> {
        var enviados = 0
        var rechazados = 0
        dao.pendientesDeEnviar().chunked(TAMANO_LOTE).forEach { lote ->
            val peticion = SubidaSyncRequestDto(lote.map { it.aSync(dao.lineas(it.uuid)) })
            val respuesta = api.subirSync(peticion)
            respuesta.resultados.orEmpty().forEach { r ->
                if (anotar(r)) enviados++ else rechazados++
            }
        }
        return enviados to rechazados
    }

    /** Guarda en el móvil el resultado de un documento. Devuelve false si fue rechazado. */
    private suspend fun anotar(r: ResultadoSyncDto): Boolean = when (r.resultado) {
        "RECHAZADO" -> {
            dao.marcarEnvio(r.uuid, null, EstadoSync.ERROR, r.mensaje ?: "El servidor lo ha rechazado")
            false
        }
        // CREADO, ACTUALIZADO, ELIMINADO o DESCARTADO: el servidor ya tiene la versión buena
        else -> {
            dao.marcarEnvio(r.uuid, r.id, EstadoSync.SINCRONIZADO, null)
            true
        }
    }

    // ------------------------------------------------------------ 2. ficheros

    /**
     * Sube las fotos y PDF pendientes de los documentos que ya están en el
     * servidor. Si uno falla por la red se para (se reintentará después);
     * si el servidor lo rechaza (p. ej. 409), se marca el documento con el error.
     */
    private suspend fun subirFicheros(): Int {
        var subidos = 0
        for (f in dao.ficherosSinSubir()) {
            val doc = dao.porUuid(f.documentoUuid) ?: continue
            val idDocumento = doc.idServidor ?: continue
            val fichero = f.rutaLocal?.let(::File)
            if (fichero == null || !fichero.exists()) {
                // Ya no está en el móvil: no se puede subir; se marca para no intentarlo siempre
                dao.marcarFicheroSubido(f.idLocal, null)
                continue
            }
            try {
                val parte = MultipartBody.Part.createFormData(
                    "fichero", fichero.name, fichero.asRequestBody((f.tipoMime ?: "application/octet-stream").toMediaType())
                )
                val subido = api.subirFichero(idDocumento, parte)
                dao.marcarFicheroSubido(f.idLocal, subido.id)
                subidos++
            } catch (e: HttpException) {
                if (esTemporal(e) || esSesionCaducada(e)) throw e
                dao.marcarFicheroSubido(f.idLocal, null)
                dao.marcarEnvio(doc.uuid, null, EstadoSync.ERROR, "No se ha podido subir la página ${f.pagina}: ${mensajeDeError(e)}")
            }
        }
        return subidos
    }

    // ------------------------------------------------------------ utilidades

    /** Documento local -> elemento del lote que se envía. */
    private fun DocumentoEntity.aSync(lineas: List<LineaEntity>) = DocumentoSyncDto(
        documento = DocumentoRequestDto(
            uuid = uuid, tipo = tipo, proveedorId = proveedorId, numero = numero, fechaEmision = fechaEmision,
            baseImponible = baseImponible, cuotaIva = cuotaIva, total = total,
            textoOcr = textoOcr, observaciones = observaciones,
            lineas = lineas.map { LineaRequestDto(it.descripcion, it.cantidad, it.precioUnitario, it.ivaPorcentaje, it.importe) }
        ),
        modificadoEn = Instant.ofEpochMilli(modificadoEn).toString(),
        eliminado = eliminado,
        proveedorNif = proveedorNif,
        proveedorNombre = proveedorNombre
    )

    companion object {
        /** Máximo de documentos por envío (el servidor no admite más). */
        const val TAMANO_LOTE = 100

        /** Errores que se arreglan solos esperando: sin red, servidor caído o demasiadas peticiones (429). */
        fun esTemporal(e: Throwable): Boolean = when (e) {
            is IOException -> true
            is HttpException -> e.code() == 429 || e.code() == 408 || e.code() >= 500
            else -> false
        }
    }
}
