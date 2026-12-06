package com.tufactuscan.app.data.repositorio

import com.tufactuscan.app.data.remote.TuFactuScanApi
import com.tufactuscan.app.data.remote.dto.ProveedorDto
import com.tufactuscan.app.data.remote.esSesionCaducada
import com.tufactuscan.app.data.remote.mensajeDeError
import retrofit2.HttpException

/**
 * Acceso a los proveedores de la empresa.
 *
 * Uso: lo llama RevisionViewModel para identificar el proveedor a partir
 * del NIF que ha leído el OCR.
 */
class ProveedorRepository(private val api: TuFactuScanApi) {

    /**
     * Busca el proveedor por NIF.
     * Devuelve Ok(proveedor) si existe, Ok(null) si no existe (proveedor nuevo)
     * o Error si no se ha podido consultar.
     */
    suspend fun buscarPorNif(nif: String): Resultado<ProveedorDto?> = try {
        Resultado.Ok(api.proveedorPorNif(nif))
    } catch (e: HttpException) {
        if (e.code() == 404) Resultado.Ok(null)
        else Resultado.Error(mensajeDeError(e), sesionCaducada = esSesionCaducada(e))
    } catch (e: Exception) {
        Resultado.Error(mensajeDeError(e))
    }
}
