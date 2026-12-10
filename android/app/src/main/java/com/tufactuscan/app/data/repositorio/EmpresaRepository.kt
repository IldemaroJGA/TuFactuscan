package com.tufactuscan.app.data.repositorio

import com.tufactuscan.app.data.remote.TuFactuScanApi
import com.tufactuscan.app.data.remote.dto.CambioFiscalDto
import com.tufactuscan.app.data.remote.dto.ContactoDto
import com.tufactuscan.app.data.remote.dto.DatosFiscalesDto
import com.tufactuscan.app.data.remote.dto.EmpresaDto
import com.tufactuscan.app.data.sesion.SesionRepository
import com.tufactuscan.app.data.sesion.VersionFiscal

/** Versión del historial que viene del servidor -> la que se guarda en la sesión. */
fun DatosFiscalesDto.aVersionFiscal() = VersionFiscal(validoDesde, codigoPostal.orEmpty(), municipio.orEmpty())

/**
 * Datos de la empresa (pantalla «Datos de la empresa», solo administrador).
 *
 * Uso: lo llaman EmpresaViewModel y CambioFiscalViewModel. Necesita conexión.
 * Cada vez que recibe los datos de la empresa actualiza la sesión (razón
 * social, domicilio vigente e historial), así la comprobación del cliente en
 * las facturas usa los datos nuevos desde ese momento.
 */
class EmpresaRepository(
    private val api: TuFactuScanApi,
    private val sesiones: SesionRepository
) {

    /** Datos vigentes, contacto e historial fiscal. */
    suspend fun consultar(): ResultadoAccion<EmpresaDto> = accion { api.empresa().also { actualizarSesion(it) } }

    /** Cambia nombre comercial, correo y teléfono (sin trámite). */
    suspend fun cambiarContacto(datos: ContactoDto): ResultadoAccion<EmpresaDto> =
        accion { api.cambiarContacto(datos).also { actualizarSesion(it) } }

    /** Trámite protegido: crea una versión nueva de los datos fiscales. */
    suspend fun cambiarDatosFiscales(datos: CambioFiscalDto): ResultadoAccion<EmpresaDto> =
        accion { api.cambiarDatosFiscales(datos).also { actualizarSesion(it) } }

    /** Copia a la sesión la razón social, el domicilio vigente y el historial. */
    private suspend fun actualizarSesion(e: EmpresaDto) {
        sesiones.actualizarEmpresa(
            nombre = e.razonSocial,
            codigoPostal = e.codigoPostal.orEmpty(),
            municipio = e.municipio.orEmpty(),
            historial = e.historial.orEmpty().map { it.aVersionFiscal() }
        )
    }
}
