package com.tufactuscan.app.data.remote

import com.tufactuscan.app.data.remote.dto.DocumentoDetalleDto
import com.tufactuscan.app.data.remote.dto.DocumentoResumenDto
import com.tufactuscan.app.data.remote.dto.EstadoRequestDto
import com.tufactuscan.app.data.remote.dto.LoginRequestDto
import com.tufactuscan.app.data.remote.dto.LoginResponseDto
import com.tufactuscan.app.data.remote.dto.PaginaDto
import com.tufactuscan.app.data.remote.dto.ProveedorDto
import com.tufactuscan.app.data.remote.dto.UsuarioDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * Endpoints de la API REST de TuFactuScan que usa la app.
 *
 * Uso: Retrofit genera la implementación a partir de las anotaciones.
 * Cada función es "suspend": se llama desde una corrutina y no bloquea la
 * interfaz mientras espera la respuesta del servidor. El token JWT lo añade
 * automáticamente [AuthInterceptor], así que aquí no aparece.
 */
interface TuFactuScanApi {

    /** Inicia sesión y devuelve el token. */
    @POST("api/auth/login")
    suspend fun login(@Body peticion: LoginRequestDto): LoginResponseDto

    /** Datos del usuario autenticado (sirve para comprobar que el token sigue siendo válido). */
    @GET("api/auth/me")
    suspend fun yo(): UsuarioDto

    /**
     * Listado paginado de documentos de la empresa.
     * Los filtros son opcionales: si se pasan como null, Retrofit no los envía.
     */
    @GET("api/documentos")
    suspend fun documentos(
        @Query("tipo") tipo: String? = null,
        @Query("estado") estado: String? = null,
        @Query("q") texto: String? = null,
        @Query("page") pagina: Int = 0,
        @Query("size") tamano: Int = 50
    ): PaginaDto<DocumentoResumenDto>

    /** Documento completo: datos, líneas, ficheros adjuntos y albaranes vinculados. */
    @GET("api/documentos/{id}")
    suspend fun documento(@Path("id") id: Long): DocumentoDetalleDto

    /** Cambia el estado (PENDIENTE, REVISADO o PAGADO). El backend solo lo permite a un ADMIN. */
    @PATCH("api/documentos/{id}/estado")
    suspend fun cambiarEstado(@Path("id") id: Long, @Body peticion: EstadoRequestDto): DocumentoDetalleDto

    /** Busca un proveedor de la empresa por su NIF. Responde 404 si no existe. */
    @GET("api/proveedores/nif/{nif}")
    suspend fun proveedorPorNif(@Path("nif") nif: String): ProveedorDto
}
