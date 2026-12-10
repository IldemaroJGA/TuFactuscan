package com.tufactuscan.app.ui.admin

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tufactuscan.app.data.remote.dto.DatosFiscalesDto
import com.tufactuscan.app.data.remote.dto.EmpresaDto
import com.tufactuscan.app.ui.comun.DisenoAdaptable
import com.tufactuscan.app.ui.comun.NavegacionDeslizante
import com.tufactuscan.app.ui.theme.IndigoOscuro
import com.tufactuscan.app.ui.theme.IndigoSuave
import com.tufactuscan.app.util.Formato
import java.time.LocalDate

/**
 * Pantalla «Datos de la empresa» (solo administrador).
 *
 * Uso: se abre desde el menú del círculo del usuario; [onVolver] vuelve a los
 * documentos. Dos niveles de protección:
 * - Datos fiscales (NIF, tipo de empresa, razón social y domicilio fiscal):
 *   bloqueados; solo se cambian con «Cambiar datos fiscales», un trámite
 *   protegido que entra deslizándose ([crearCambioFiscal] crea su ViewModel).
 *   El NIF no se cambia nunca: si cambia, es otra empresa.
 * - Contacto (nombre comercial, correo y teléfono): se edita directamente.
 * Abajo, el historial de cambios fiscales (quién, cuándo, desde qué fecha y por qué).
 * En tablet, en dos columnas; en móvil, una debajo de otra.
 */
@Composable
fun EmpresaScreen(
    viewModel: EmpresaViewModel,
    crearCambioFiscal: (EmpresaDto) -> CambioFiscalViewModel,
    onVolver: () -> Unit
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val avisos = remember { SnackbarHostState() }
    // Cada vez que se abre la pantalla se descargan los datos actualizados
    LaunchedEffect(Unit) { viewModel.cargar() }

    LaunchedEffect(estado.aviso) {
        estado.aviso?.let {
            avisos.showSnackbar(it)
            viewModel.avisoMostrado()
        }
    }

    val empresa = estado.empresa
    // El trámite se abre encima de esta pantalla; el botón «atrás» lo cierra
    BackHandler(enabled = estado.cambioAbierto) { viewModel.cerrarCambio() }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        NavegacionDeslizante(
            seleccionado = if (estado.cambioAbierto) empresa else null,
            clave = { estado.aperturasCambio },
            onVolver = { viewModel.cerrarCambio() },
            ayuda = null,
            lista = {
                Column(Modifier.fillMaxSize()) {
                    CabeceraAdmin("Datos de la empresa", "Documentos", onVolver)
                    when {
                        empresa != null -> ContenidoEmpresa(empresa, estado, viewModel)
                        estado.cargando -> Cargando()
                        else -> Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextoError(estado.error ?: "No se han podido cargar los datos")
                            OutlinedButton(onClick = viewModel::cargar) { Text("Reintentar") }
                        }
                    }
                }
            },
            detalle = { datos ->
                // Nombre completo: aquí "viewModel" es el parámetro de la pantalla
                val vmCambio = androidx.lifecycle.viewmodel.compose.viewModel(key = "cambio-fiscal-${estado.aperturasCambio}") { crearCambioFiscal(datos) }
                CambioFiscalScreen(
                    viewModel = vmCambio,
                    onCancelar = { viewModel.cerrarCambio() },
                    onTerminado = { nueva -> viewModel.cerrarCambio(nueva) }
                )
            }
        )
        SnackbarHost(avisos, Modifier.align(Alignment.BottomCenter))
    }
}

/** Contenido de la pantalla: datos fiscales, contacto e historial. */
@Composable
private fun ContenidoEmpresa(empresa: EmpresaDto, estado: EmpresaUiState, vm: EmpresaViewModel) {
    DisenoAdaptable { esTablet ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AvisoAdmin("Estos datos deben coincidir con los que figuran como cliente en las facturas que recibes: la app los compara con cada documento escaneado.")
            if (esTablet) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) { TarjetaFiscal(empresa, vm) }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        TarjetaContacto(estado, vm)
                        TarjetaHistorial(empresa)
                    }
                }
            } else {
                TarjetaFiscal(empresa, vm)
                TarjetaContacto(estado, vm)
                TarjetaHistorial(empresa)
            }
        }
    }
}

/** Datos fiscales bloqueados y el botón del trámite protegido. */
@Composable
private fun TarjetaFiscal(empresa: EmpresaDto, vm: EmpresaViewModel) {
    TarjetaAdmin(titulo = "Datos fiscales", subtitulo = "Solo se cambian con el trámite protegido") {
        DatoBloqueado("NIF / CIF", empresa.nif)
        DatoBloqueado("Tipo de empresa", CambioFiscalViewModel.etiquetaForma(empresa.formaJuridica))
        DatoBloqueado("Razón social", empresa.razonSocial)
        DatoBloqueado("Domicilio fiscal", listOfNotNull(
            empresa.direccion,
            listOfNotNull(empresa.codigoPostal, empresa.municipio).joinToString(" ").ifBlank { null },
            empresa.provincia?.let { "($it)" }
        ).joinToString(", "))
        programado(empresa)?.let { v ->
            AvisoAdmin("Cambio programado: desde el ${Formato.fecha(v.validoDesde)} valdrán los datos nuevos " +
                "(${listOfNotNull(v.codigoPostal, v.municipio).joinToString(" ")}). Hasta entonces siguen vigentes estos.",
                IndigoSuave, IndigoOscuro)
        }
        OutlinedButton(onClick = vm::abrirCambio, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
            Text("Cambiar datos fiscales")
        }
        Text("El NIF no se puede cambiar: si cambia, es otra empresa y hay que registrarla de nuevo.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Contacto de la empresa: se edita y se guarda directamente. */
@Composable
private fun TarjetaContacto(estado: EmpresaUiState, vm: EmpresaViewModel) {
    val c = estado.contacto
    val e = estado.erroresContacto
    TarjetaAdmin(titulo = "Contacto", subtitulo = "No afecta a la comprobación de las facturas") {
        CampoAdmin("Nombre comercial (opcional)", c.nombreComercial, e["nombreComercial"], mayusculas = true) { v ->
            vm.editarContacto("nombreComercial") { copy(nombreComercial = v) }
        }
        CampoAdmin("Correo de la empresa", c.email, e["email"], teclado = KeyboardType.Email) { v ->
            vm.editarContacto("email") { copy(email = v.trim()) }
        }
        CampoAdmin("Teléfono", c.telefono, e["telefono"], teclado = KeyboardType.Phone) { v ->
            vm.editarContacto("telefono") { copy(telefono = v) }
        }
        estado.errorContacto?.let { TextoError(it) }
        BotonPrincipal("Guardar contacto", estado.guardandoContacto, vm::guardarContacto)
    }
}

/** Historial de los datos fiscales: una línea por versión, la más reciente primero. */
@Composable
private fun TarjetaHistorial(empresa: EmpresaDto) {
    val historial = empresa.historial.orEmpty()
    TarjetaAdmin(titulo = "Historial de datos fiscales", subtitulo = "Cada factura se comprueba con los datos vigentes en su fecha") {
        historial.forEachIndexed { i, v ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                val futuro = esFutura(v)
                Text("Desde el ${Formato.fecha(v.validoDesde)}" + if (futuro) " · programado" else "",
                    style = MaterialTheme.typography.titleSmall, color = if (futuro) IndigoOscuro else MaterialTheme.colorScheme.onSurface)
                Text("${v.razonSocial} · ${CambioFiscalViewModel.etiquetaForma(v.formaJuridica)}", style = MaterialTheme.typography.bodyMedium)
                Text(listOfNotNull(v.direccion, listOfNotNull(v.codigoPostal, v.municipio).joinToString(" ")).joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium)
                Text("${v.motivo} · ${v.usuario ?: "Automático"}", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Versión con fecha futura que aún no está en vigor (la más reciente, si lo es). */
private fun programado(empresa: EmpresaDto): DatosFiscalesDto? = empresa.historial?.firstOrNull()?.takeIf { esFutura(it) }

private fun esFutura(v: DatosFiscalesDto): Boolean =
    runCatching { LocalDate.parse(v.validoDesde.take(10)).isAfter(LocalDate.now()) }.getOrDefault(false)
