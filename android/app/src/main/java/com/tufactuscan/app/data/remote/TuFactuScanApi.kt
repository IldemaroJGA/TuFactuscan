package com.tufactuscan.app.data.remote

import com.tufactuscan.app.data.remote.dto.CambioFiscalDto
import com.tufactuscan.app.data.remote.dto.CambioPasswordDto
import com.tufactuscan.app.data.remote.dto.CambiosResponseDto
import com.tufactuscan.app.data.remote.dto.ContactoDto
import com.tufactuscan.app.data.remote.dto.DatosFiscalesDto
import com.tufactuscan.app.data.remote.dto.EmpresaDto
import com.tufactuscan.app.data.remote.dto.ProveedorRequestDto
import com.tufactuscan.app.data.remote.dto.UsuarioAdminDto
import com.tufactuscan.app.data.remote.dto.UsuarioCrearDto
import com.tufactuscan.app.data.remote.dto.UsuarioEditarDto
import com.tufactuscan.app.data.remote.dto.VinculacionDto
import com.tufactuscan.app.data.remote.dto.VincularRequestDto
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
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Streaming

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

    /**
     * Vincula albaranes a una factura (solo ADMIN). Se añaden a los que ya tuviera.
     * El servidor comprueba que son albaranes del mismo proveedor y que no están en otra factura.
     */
    @PUT("api/documentos/{facturaId}/albaranes")
    suspend fun vincularAlbaranes(@Path("facturaId") facturaId: Long, @Body datos: VincularRequestDto): VinculacionDto

    /** Quita un albarán de una factura (solo ADMIN). El albarán no se borra. */
    @DELETE("api/documentos/{facturaId}/albaranes/{albaranId}")
    suspend fun desvincularAlbaran(@Path("facturaId") facturaId: Long, @Path("albaranId") albaranId: Long): VinculacionDto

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

    /** Descarga una página o el PDF de un documento (para verlo en el detalle). */
    @Streaming
    @GET("api/ficheros/{id}")
    suspend fun descargarFichero(@Path("id") id: Long): ResponseBody

    /** Sube una página escaneada (JPEG) o el PDF de un documento que ya está en el servidor. */
    @Multipart
    @POST("api/documentos/{id}/ficheros")
    suspend fun subirFichero(@Path("id") id: Long, @Part fichero: MultipartBody.Part): FicheroDto

    // ------------------------------------------------------------ administración: usuarios (solo ADMIN)

    /** Usuarios de la empresa. */
    @GET("api/usuarios")
    suspend fun usuarios(): List<UsuarioAdminDto>

    /** Da de alta un empleado con su contraseña inicial. */
    @POST("api/usuarios")
    suspend fun crearUsuario(@Body datos: UsuarioCrearDto): UsuarioAdminDto

    /** Edita nombre, apellidos, rol y si está activo. */
    @PUT("api/usuarios/{id}")
    suspend fun editarUsuario(@Path("id") id: Long, @Body datos: UsuarioEditarDto): UsuarioAdminDto

    /** Desactiva un usuario (pierde el acceso al momento; no se borra). Responde 204 sin cuerpo. */
    @DELETE("api/usuarios/{id}")
    suspend fun desactivarUsuario(@Path("id") id: Long): Response<Unit>

    /** Cambia la contraseña propia (cualquier usuario). Responde 204 sin cuerpo. */
    @PUT("api/usuarios/me/password")
    suspend fun cambiarPassword(@Body datos: CambioPasswordDto): Response<Unit>

    // ------------------------------------------------------------ administración: proveedores

    /** Lista de proveedores de la empresa (para refrescar la copia local). */
    @GET("api/proveedores")
    suspend fun proveedores(): List<ProveedorDto>

    @POST("api/proveedores")
    suspend fun crearProveedor(@Body datos: ProveedorRequestDto): ProveedorDto

    @PUT("api/proveedores/{id}")
    suspend fun editarProveedor(@Path("id") id: Long, @Body datos: ProveedorRequestDto): ProveedorDto

    /** Borra un proveedor (solo ADMIN); sus documentos quedan sin proveedor. Responde 204 sin cuerpo. */
    @DELETE("api/proveedores/{id}")
    suspend fun borrarProveedor(@Path("id") id: Long): Response<Unit>

    // ------------------------------------------------------------ administración: datos de la empresa

    /** Datos de la empresa con su historial fiscal (solo ADMIN). */
    @GET("api/empresa")
    suspend fun empresa(): EmpresaDto

    /** Cambia nombre comercial, correo y teléfono (solo ADMIN). */
    @PUT("api/empresa/contacto")
    suspend fun cambiarContacto(@Body datos: ContactoDto): EmpresaDto

    /** Trámite protegido: crea una versión nueva de los datos fiscales (solo ADMIN). */
    @POST("api/empresa/datos-fiscales")
    suspend fun cambiarDatosFiscales(@Body datos: CambioFiscalDto): EmpresaDto

    /** Historial fiscal (cualquier usuario): la app lo usa para comprobar cada factura con los datos de su fecha. */
    @GET("api/empresa/datos-fiscales")
    suspend fun historialFiscal(): List<DatosFiscalesDto>
}
