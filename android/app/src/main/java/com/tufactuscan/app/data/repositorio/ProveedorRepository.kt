package com.tufactuscan.app.data.repositorio

import com.tufactuscan.app.data.local.ProveedorDao
import com.tufactuscan.app.data.local.aDto
import com.tufactuscan.app.data.local.aEntidad
import com.tufactuscan.app.data.remote.TuFactuScanApi
import com.tufactuscan.app.data.remote.dto.ProveedorDto
import com.tufactuscan.app.data.remote.dto.ProveedorRequestDto
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import com.tufactuscan.app.data.remote.esSesionCaducada
import com.tufactuscan.app.data.remote.mensajeDeError
import retrofit2.HttpException

/**
 * Acceso a los proveedores de la empresa.
 *
 * Uso:
 * - RevisionViewModel identifica el proveedor a partir del NIF que ha leído
 *   el OCR. Busca primero en la copia local (funciona sin conexión) y, si no
 *   lo encuentra, pregunta al servidor.
 * - La pantalla «Proveedores» lista y busca en la copia local ([observar]) y
 *   crea, edita o borra en el servidor (necesita conexión); cada cambio se
 *   copia al móvil, así la lista se actualiza al momento.
 */
class ProveedorRepository(
    private val api: TuFactuScanApi,
    private val dao: ProveedorDao
) {

    /**
     * Busca el proveedor por NIF.
     * Devuelve Ok(proveedor) si existe, Ok(null) si no existe (proveedor nuevo)
     * o Error si no está en el móvil y no se ha podido consultar al servidor.
     */
    suspend fun buscarPorNif(nif: String): Resultado<ProveedorDto?> {
        dao.porNif(nif)?.let { return Resultado.Ok(it.aDto()) }
        return try {
            val proveedor = api.proveedorPorNif(nif)
            dao.guardar(listOf(proveedor.aEntidad()))   // la próxima vez ya estará en el móvil
            Resultado.Ok(proveedor)
        } catch (e: HttpException) {
            if (e.code() == 404) Resultado.Ok(null)
            else Resultado.Error(mensajeDeError(e), sesionCaducada = esSesionCaducada(e))
        } catch (e: Exception) {
            Resultado.Error("Sin conexión: no se ha podido comprobar el proveedor. Puedes guardar igualmente.")
        }
    }

    /** Lista local filtrada por nombre o NIF (vacío = todos). Funciona sin conexión. */
    fun observar(texto: String): Flow<List<ProveedorDto>> =
        dao.observar(texto.trim()).map { lista -> lista.map { it.aDto() } }

    /**
     * Descarga la lista del servidor y sustituye la copia local (al abrir la
     * pantalla). Sin conexión no hace nada: se sigue viendo la copia guardada.
     */
    suspend fun actualizarDesdeServidor(): ResultadoAccion<Unit> =
        accion { dao.reemplazar(api.proveedores().map { it.aEntidad() }) }

    suspend fun crear(datos: ProveedorRequestDto): ResultadoAccion<ProveedorDto> =
        accion { api.crearProveedor(datos).also { dao.guardar(listOf(it.aEntidad())) } }

    suspend fun editar(id: Long, datos: ProveedorRequestDto): ResultadoAccion<ProveedorDto> =
        accion { api.editarProveedor(id, datos).also { dao.guardar(listOf(it.aEntidad())) } }

    /** Borra el proveedor (solo administrador). Sus documentos quedan sin proveedor. */
    suspend fun borrar(id: Long): ResultadoAccion<Unit> =
        accion {
            api.borrarProveedor(id).comprobar()
            dao.borrar(id)
        }
}
