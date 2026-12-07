package com.tufactuscan.app.data.repositorio

import com.tufactuscan.app.data.local.ProveedorDao
import com.tufactuscan.app.data.local.aDto
import com.tufactuscan.app.data.local.aEntidad
import com.tufactuscan.app.data.remote.TuFactuScanApi
import com.tufactuscan.app.data.remote.dto.ProveedorDto
import com.tufactuscan.app.data.remote.esSesionCaducada
import com.tufactuscan.app.data.remote.mensajeDeError
import retrofit2.HttpException

/**
 * Acceso a los proveedores de la empresa.
 *
 * Uso: lo llama RevisionViewModel para identificar el proveedor a partir
 * del NIF que ha leído el OCR. Busca primero en la copia local (funciona
 * sin conexión) y, si no lo encuentra, pregunta al servidor.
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
}
