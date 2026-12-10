package com.tufactuscan.app.data.repositorio

import androidx.room.withTransaction
import com.tufactuscan.app.data.local.AlmacenFicheros
import com.tufactuscan.app.data.local.BaseDatosLocal
import com.tufactuscan.app.data.local.DocumentoEntity
import com.tufactuscan.app.data.local.EstadoSync
import com.tufactuscan.app.data.local.FicheroEntity
import com.tufactuscan.app.data.local.MetadatoEntity
import com.tufactuscan.app.data.local.SIN_ID
import com.tufactuscan.app.data.local.aDetalle
import com.tufactuscan.app.data.local.aEntidad
import com.tufactuscan.app.data.local.aResumen
import com.tufactuscan.app.data.local.ficherosEntidad
import com.tufactuscan.app.data.local.lineasEntidad
import com.tufactuscan.app.data.remote.TuFactuScanApi
import com.tufactuscan.app.data.remote.dto.CambiosResponseDto
import com.tufactuscan.app.data.remote.dto.DocumentoDetalleDto
import com.tufactuscan.app.data.remote.dto.DocumentoResumenDto
import com.tufactuscan.app.data.remote.dto.EstadoRequestDto
import com.tufactuscan.app.data.remote.dto.VinculacionDto
import com.tufactuscan.app.data.remote.dto.VincularRequestDto
import com.tufactuscan.app.data.remote.esSesionCaducada
import com.tufactuscan.app.data.remote.mensajeDeError
import com.tufactuscan.app.data.sync.ProgramadorSync
import com.tufactuscan.app.escaner.Captura
import com.tufactuscan.app.escaner.Origen
import com.tufactuscan.app.data.remote.dto.FicheroDto
import android.net.Uri
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * Resumen del listado (tarjeta «Resumen»), calculado con todos los documentos de la empresa.
 * - [pendientePago]: suma de las facturas que no están pagadas.
 * - [esteMes]: documentos con fecha de este mes.
 * - [albaranesSinFactura]: albaranes que aún no están vinculados a una factura.
 * - [sinEnviar]: documentos guardados en el dispositivo que no han llegado al servidor.
 */
data class ResumenDocumentos(
    val pendientePago: BigDecimal = BigDecimal.ZERO,
    val esteMes: Int = 0,
    val albaranesSinFactura: Int = 0,
    val sinEnviar: Int = 0
)

/**
 * Datos de un documento nuevo, ya revisados por el usuario.
 * Uso: lo construye RevisionViewModel y se lo pasa a [DocumentoRepository.guardarBorrador].
 */
data class NuevoDocumento(
    val tipo: String,
    val numero: String?,
    val fechaEmision: LocalDate,
    val baseImponible: BigDecimal?,
    val cuotaIva: BigDecimal?,
    val total: BigDecimal,
    val proveedorId: Long?,
    val proveedorNombre: String?,
    val proveedorNif: String?,
    val textoOcr: String?,
    val observaciones: String?,
    val usuarioNombre: String?
)

/**
 * Acceso a los documentos (facturas y albaranes) con modo sin conexión.
 *
 * Cómo funciona ("offline first"):
 * - Las pantallas leen SIEMPRE de la base de datos local con funciones que
 *   devuelven Flow: cuando la copia cambia, la pantalla se actualiza sola.
 * - [descargarCambios] trae del servidor lo que ha cambiado desde la última
 *   vez y lo aplica a la copia local. Si no hay conexión, la app sigue
 *   mostrando lo que ya tenía.
 * - [guardarBorrador] guarda un documento escaneado en el móvil, como
 *   pendiente de enviar, y programa el envío para cuando haya conexión
 *   (lo hace el Sincronizador en segundo plano).
 * - [cambiarEstado] necesita conexión: el cambio se hace en el servidor y
 *   después se copia en local.
 */
class DocumentoRepository(
    private val api: TuFactuScanApi,
    private val bd: BaseDatosLocal,
    private val almacen: AlmacenFicheros,
    private val programador: ProgramadorSync
) {
    private val dao = bd.documentos()
    private val metadatos = bd.proveedores()

    // ------------------------------------------------------------ lectura (copia local)

    /** Listado con filtros opcionales. Busca el texto en el número y en el proveedor. */
    fun observarListado(tipo: String?, estado: String?, texto: String?): Flow<List<DocumentoResumenDto>> =
        dao.observarListado(tipo, estado, texto?.trim()?.takeIf { it.isNotEmpty() })
            .map { filas -> filas.map { it.aResumen() } }

    /** Documento completo (con líneas, ficheros y albaranes vinculados), o null si ya no está. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observarDetalle(uuid: String): Flow<DocumentoDetalleDto?> =
        dao.observarCompleto(uuid).flatMapLatest { completo ->
            val facturaId = completo?.documento?.idServidor
            when {
                completo == null -> flowOf(null)
                facturaId == null || completo.documento.tipo != "FACTURA" -> flowOf(completo.aDetalle(emptyList()))
                else -> dao.observarAlbaranes(facturaId).map { completo.aDetalle(it) }
            }
        }

    /** Número de documentos guardados en el móvil que aún no están en el servidor. */
    fun observarSinEnviar(): Flow<Int> = dao.observarSinEnviar()

    /** Resumen para la tarjeta del listado. Se recalcula solo cuando cambia la copia local. */
    fun observarResumen(): Flow<ResumenDocumentos> = dao.observarParaResumen().map { filas ->
        val mes = LocalDate.now().toString().take(7)   // "2026-12"
        ResumenDocumentos(
            pendientePago = filas.filter { it.tipo == "FACTURA" && it.estado != "PAGADO" }
                .mapNotNull { it.total }.fold(BigDecimal.ZERO, BigDecimal::add),
            esteMes = filas.count { it.fechaEmision?.startsWith(mes) == true },
            albaranesSinFactura = filas.count { it.tipo == "ALBARAN" && it.facturaId == null },
            sinEnviar = filas.count { it.estadoSync != EstadoSync.SINCRONIZADO }
        )
    }

    suspend fun contarSinEnviar(): Int = dao.contarSinEnviar()

    // ------------------------------------------------------------ descarga desde el servidor

    /**
     * Descarga lo que ha cambiado en el servidor desde la última vez y lo
     * copia en el móvil. La primera vez descarga todo.
     * Devuelve cuántos documentos han llegado.
     */
    suspend fun descargarCambios(): Resultado<Int> = try {
        val desde = metadatos.metadato(ULTIMA_DESCARGA)
        val cambios = api.cambios(desde)
        aplicar(cambios)
        metadatos.guardarMetadato(MetadatoEntity(ULTIMA_DESCARGA, cambios.servidorAhora))
        Resultado.Ok(cambios.documentos.orEmpty().size)
    } catch (e: Exception) {
        Resultado.Error(mensajeDeError(e), sesionCaducada = esSesionCaducada(e))
    }

    /**
     * Aplica los cambios del servidor en una sola transacción. Un documento
     * que en el móvil tiene cambios sin enviar NO se sobrescribe: primero se
     * enviará y el servidor decidirá cuál es el más reciente.
     */
    private suspend fun aplicar(cambios: CambiosResponseDto) {
        val borrados = mutableListOf<String>()
        bd.withTransaction {
            cambios.documentos.orEmpty().forEach { dto ->
                val local = dao.porUuid(dto.uuid)
                if (local == null || local.estadoSync == EstadoSync.SINCRONIZADO) {
                    dao.guardarCompleto(dto.aEntidad(), dto.lineasEntidad(), ficherosFusionados(dto))
                }
            }
            cambios.eliminados.orEmpty().forEach { uuid ->
                val local = dao.porUuid(uuid)
                if (local != null && local.estadoSync == EstadoSync.SINCRONIZADO) {
                    dao.borrar(uuid)   // sus líneas y ficheros se borran en cascada
                    borrados += uuid
                }
            }
            cambios.proveedores?.let { lista -> metadatos.reemplazar(lista.map { it.aEntidad() }) }
        }
        borrados.forEach { almacen.borrar(it) }
    }

    // ------------------------------------------------------------ escritura

    /**
     * Guarda en el móvil un documento recién revisado, con sus páginas o su
     * PDF, como PENDIENTE de enviar. Funciona sin conexión.
     * Devuelve el uuid del documento.
     */
    suspend fun guardarBorrador(datos: NuevoDocumento, captura: Captura): Resultado<String> {
        val uuid = UUID.randomUUID().toString()
        return try {
            val ficheros = almacen.copiar(uuid, captura)
            val ahora = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS)
            val documento = DocumentoEntity(
                uuid = uuid, idServidor = null, tipo = datos.tipo, numero = datos.numero,
                fechaEmision = datos.fechaEmision.toString(),
                baseImponible = datos.baseImponible, cuotaIva = datos.cuotaIva, total = datos.total,
                estado = "PENDIENTE",
                proveedorId = datos.proveedorId, proveedorNombre = datos.proveedorNombre, proveedorNif = datos.proveedorNif,
                facturaId = null, facturaNumero = null,
                textoOcr = datos.textoOcr, observaciones = datos.observaciones,
                usuarioId = null, usuarioNombre = datos.usuarioNombre,
                creadoEn = ahora.toString(), actualizadoEn = ahora.toString(),
                modificadoEn = System.currentTimeMillis(),
                estadoSync = EstadoSync.PENDIENTE
            )
            dao.guardarCompleto(documento, emptyList(), ficheros)
            programador.programar()   // se enviará en cuanto haya conexión
            Resultado.Ok(uuid)
        } catch (e: Exception) {
            almacen.borrar(uuid)   // no deja ficheros sueltos si algo falla
            Resultado.Error("No se ha podido guardar el documento: ${e.message ?: "error desconocido"}")
        }
    }

    /**
     * Cambia el estado del documento en el servidor (necesita conexión) y
     * copia el resultado en el móvil. Un documento que aún no se ha enviado
     * no tiene id en el servidor y no se puede cambiar todavía.
     */
    suspend fun cambiarEstado(id: Long, estado: String): Resultado<DocumentoDetalleDto> {
        if (id == SIN_ID) return Resultado.Error("Este documento aún no se ha enviado al servidor. Podrás cambiar su estado cuando se envíe.")
        return try {
            val dto = api.cambiarEstado(id, EstadoRequestDto(estado))
            dao.guardarCompleto(dto.aEntidad(), dto.lineasEntidad(), ficherosFusionados(dto))
            Resultado.Ok(dto)
        } catch (e: Exception) {
            Resultado.Error(mensajeDeError(e), sesionCaducada = esSesionCaducada(e))
        }
    }

    // ------------------------------------------------------------ vinculación albarán - factura (solo ADMIN)

    /**
     * Albaranes que se pueden vincular a una factura del proveedor
     * [proveedorId]: del mismo proveedor, sin factura y ya enviados. Se leen
     * de la copia local; uno guardado sin conexión aparecerá cuando se envíe.
     */
    suspend fun albaranesParaVincular(proveedorId: Long): List<DocumentoResumenDto> =
        dao.albaranesSinFactura(proveedorId).map { it.aResumen() }

    /**
     * Vincula albaranes a la factura en el servidor (necesita conexión) y
     * copia el vínculo en el móvil, así el detalle se actualiza solo.
     */
    suspend fun vincularAlbaranes(facturaId: Long, facturaNumero: String?, albaranIds: List<Long>): Resultado<VinculacionDto> = try {
        val r = api.vincularAlbaranes(facturaId, VincularRequestDto(albaranIds))
        dao.vincularAFactura(albaranIds, facturaId, facturaNumero)
        Resultado.Ok(r)
    } catch (e: Exception) {
        Resultado.Error(mensajeDeError(e), sesionCaducada = esSesionCaducada(e))
    }

    /** Quita un albarán de la factura en el servidor (necesita conexión) y en el móvil. */
    suspend fun desvincularAlbaran(facturaId: Long, albaranId: Long): Resultado<VinculacionDto> = try {
        val r = api.desvincularAlbaran(facturaId, albaranId)
        dao.quitarDeFactura(albaranId)
        Resultado.Ok(r)
    } catch (e: Exception) {
        Resultado.Error(mensajeDeError(e), sesionCaducada = esSesionCaducada(e))
    }

    /**
     * Ficheros de un documento que llega del servidor, sin perder los que el
     * móvil aún no ha subido (si no, se borrarían de la tabla y no se enviarían).
     */
    private suspend fun ficherosFusionados(dto: DocumentoDetalleDto): List<FicheroEntity> {
        val locales = dao.ficheros(dto.uuid)
        val delServidor = dto.ficherosEntidad(locales)
        val usados = delServidor.map { it.idLocal }.toSet()
        return delServidor + locales.filter { !it.subido && it.idLocal !in usados }
    }

    // ------------------------------------------------------------ documentos rechazados

    /**
     * Corrige un documento guardado en el dispositivo (por ejemplo, uno que el
     * servidor rechazó): actualiza sus datos, conserva sus páginas o su PDF y
     * lo deja otra vez PENDIENTE de enviar.
     */
    suspend fun corregirBorrador(uuid: String, datos: NuevoDocumento): Resultado<String> {
        val actual = dao.porUuid(uuid) ?: return Resultado.Error("El documento ya no está en el dispositivo")
        val ahora = LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS)
        dao.guardar(
            actual.copy(
                tipo = datos.tipo, numero = datos.numero, fechaEmision = datos.fechaEmision.toString(),
                baseImponible = datos.baseImponible, cuotaIva = datos.cuotaIva, total = datos.total,
                proveedorId = datos.proveedorId, proveedorNombre = datos.proveedorNombre, proveedorNif = datos.proveedorNif,
                observaciones = datos.observaciones,
                actualizadoEn = ahora.toString(), modificadoEn = System.currentTimeMillis(),
                estadoSync = EstadoSync.PENDIENTE, mensajeSync = null
            )
        )
        programador.programar()
        return Resultado.Ok(uuid)
    }

    /** Descarta un documento que solo está en el dispositivo: lo borra con sus ficheros. */
    suspend fun descartar(uuid: String) {
        dao.borrar(uuid)   // sus líneas y ficheros se borran en cascada
        almacen.borrar(uuid)
    }

    /**
     * Las páginas o el PDF guardados de un documento, como si se acabaran de
     * capturar (para abrirlo en la revisión al corregirlo). null si no tiene.
     */
    suspend fun capturaGuardada(uuid: String): Captura? {
        val ficheros = dao.ficheros(uuid).filter { it.rutaLocal != null && File(it.rutaLocal).exists() }.sortedBy { it.pagina }
        if (ficheros.isEmpty()) return null
        val pdf = ficheros.firstOrNull { it.pdf }
        return if (pdf != null) Captura(Origen.PDF, pdf = Uri.fromFile(File(requireNotNull(pdf.rutaLocal))))
        else Captura(Origen.ESCANER, paginas = ficheros.map { Uri.fromFile(File(requireNotNull(it.rutaLocal))) })
    }

    /**
     * Un fichero del documento en el dispositivo: si ya está guardado se usa
     * ese; si solo está en el servidor, se descarga una vez y se guarda para
     * poder verlo después sin conexión.
     */
    suspend fun ficheroLocal(uuid: String, fichero: FicheroDto): Resultado<File> {
        fichero.rutaLocal?.let { ruta -> File(ruta).takeIf { it.exists() }?.let { return Resultado.Ok(it) } }
        if (fichero.id == SIN_ID) return Resultado.Error("El fichero no está en el dispositivo")
        return try {
            val descargado = almacen.guardarDescarga(uuid, fichero.pagina, fichero.pdf, api.descargarFichero(fichero.id).byteStream())
            dao.actualizarRutaFichero(fichero.id, descargado.absolutePath)
            Resultado.Ok(descargado)
        } catch (e: Exception) {
            Resultado.Error(mensajeDeError(e), sesionCaducada = esSesionCaducada(e))
        }
    }

    // ------------------------------------------------------------ copia local y sesión

    /**
     * Prepara la copia local para el usuario que acaba de iniciar sesión.
     * Si la copia era de otro usuario, la borra: así nunca se ven datos de
     * otra persona ni de otra empresa en el mismo móvil.
     */
    suspend fun prepararCopiaPara(email: String) {
        val dueno = metadatos.metadato(DUENO)
        if (dueno != email) {
            borrarCopiaLocal()
            metadatos.guardarMetadato(MetadatoEntity(DUENO, email))
        }
    }

    /** Borra todos los datos y ficheros guardados en el móvil (al cerrar sesión). */
    suspend fun borrarCopiaLocal() {
        withContext(Dispatchers.IO) { bd.clearAllTables() }
        almacen.borrarTodo()
    }

    private companion object {
        /** Hora del servidor de la última descarga (se envía como "desde"). */
        const val ULTIMA_DESCARGA = "ultimaDescarga"
        /** Email del usuario al que pertenece la copia local. */
        const val DUENO = "dueno"
    }
}
