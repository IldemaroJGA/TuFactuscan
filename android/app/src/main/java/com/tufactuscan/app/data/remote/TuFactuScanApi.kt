package com.tufactuscan.app.data.remote

import com.tufactuscan.app.data.remote.dto.CambiosResponseDto
import com.tufactuscan.app.data.remote.dto.DocumentoDetalleDto
import com.tufactuscan.app.data.remote.dto.DocumentoResumenDto
import com.tufactuscan.app.data.remote.dto.EstadoRequestDto
import com.tufactuscan.app.data.remote.dto.FicheroDto
import com.tufactuscan.app.data.remote.dto.LoginRequestDto
import com.tufactuscan.app.data.remote.dto.LoginResponseDto
import com.tufactuscan.app.data.remote.dto.PaginaDto
import com.tufactuscan.app.data.remote.dto.ProveedorDto
import com.tufactuscan.app.data.remote.dto.RegistroRequestDto
import com.tufactuscan.app.data.remote.dto.SubidaSyncRequestDto
import com.tufactuscan.app.data.remote.dto.SubidaSyncResponseDto
import com.tufactuscan.app.data.remote.dto.UsuarioDto
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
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

    /** Registra un cliente nuevo (su empresa y su responsable) y devuelve la sesión iniciada, igual que el login. */
    @POST("api/auth/registro")
    suspend fun registro(@Body peticion: RegistroRequestDto): LoginResponseDto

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

    /**
     * Lo que ha cambiado en el servidor desde [desde] (fecha ISO en UTC).
     * Con desde = null devuelve todo: es la primera descarga de la copia local.
     */
    @GET("api/sync/cambios")
    suspend fun cambios(@Query("desde") desde: String? = null): CambiosResponseDto

    /** Envía un lote (máx. 100) de documentos creados o cambiados sin conexión. Responde un resultado por documento. */
    @POST("api/sync/subir")
    suspend fun subirSync(@Body peticion: SubidaSyncRequestDto): SubidaSyncResponseDto

    /** Sube una página escaneada (JPEG) o el PDF de un documento que ya está en el servidor. */
    @Multipart
    @POST("api/documentos/{id}/ficheros")
    suspend fun subirFichero(@Path("id") id: Long, @Part fichero: MultipartBody.Part): FicheroDto
}
