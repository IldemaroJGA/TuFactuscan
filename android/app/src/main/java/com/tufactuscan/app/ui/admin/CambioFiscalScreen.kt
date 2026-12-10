package com.tufactuscan.app.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tufactuscan.app.data.remote.dto.EmpresaDto
import com.tufactuscan.app.ui.comun.CampoFecha
import com.tufactuscan.app.ui.comun.DisenoAdaptable

/**
 * Trámite protegido «Cambiar datos fiscales» (solo administrador).
 *
 * Uso: entra deslizándose sobre «Datos de la empresa». Paso 1: los datos
 * nuevos, la fecha «válido desde» y el motivo. Paso 2: qué cambia (antes y
 * después), contraseña y confirmación de que se ha comprobado con la escritura
 * o el censo de Hacienda. [onCancelar] cierra sin cambios; [onTerminado]
 * recibe los datos y el historial nuevos cuando el servidor registra el cambio.
 */
@Composable
fun CambioFiscalScreen(
    viewModel: CambioFiscalViewModel,
    onCancelar: () -> Unit,
    onTerminado: (EmpresaDto) -> Unit
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    LaunchedEffect(estado.terminado) { estado.terminado?.let(onTerminado) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        CabeceraAdmin(
            if (estado.paso == PasoCambio.FORMULARIO) "Cambiar datos fiscales" else "Confirmar el cambio",
            if (estado.paso == PasoCambio.FORMULARIO) "Datos de la empresa" else "Volver a editar",
            if (estado.paso == PasoCambio.FORMULARIO) onCancelar else viewModel::volverAEditar
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (estado.paso) {
                PasoCambio.FORMULARIO -> PasoFormulario(estado, viewModel, onCancelar)
                PasoCambio.CONFIRMAR -> PasoConfirmar(estado, viewModel)
            }
        }
    }
}

/** Paso 1: datos nuevos (izquierda en tablet) y fecha y motivo (derecha). */
@Composable
private fun PasoFormulario(estado: CambioFiscalUiState, vm: CambioFiscalViewModel, onCancelar: () -> Unit) {
    AvisoAdmin("Las facturas con fecha igual o posterior a «Válido desde» se comprobarán con los datos nuevos; las anteriores, con los de antes.")
    DisenoAdaptable { esTablet ->
        if (esTablet) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) { TarjetaDatosNuevos(estado, vm) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TarjetaFechaMotivo(estado, vm)
                    BotonesPaso1(estado, vm, onCancelar)
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TarjetaDatosNuevos(estado, vm)
                TarjetaFechaMotivo(estado, vm)
                BotonesPaso1(estado, vm, onCancelar)
            }
        }
    }
}

@Composable
private fun TarjetaDatosNuevos(estado: CambioFiscalUiState, vm: CambioFiscalViewModel) {
    val f = estado.formulario
    val e = estado.errores
    TarjetaAdmin(titulo = "Datos fiscales nuevos", subtitulo = "Escríbelos tal como figuran en la escritura o en el censo de Hacienda") {
        CampoAdmin("Razón social", f.razonSocial, e["razonSocial"], mayusculas = true) { v -> vm.editar("razonSocial") { copy(razonSocial = v) } }

        Text("Tipo de empresa", style = MaterialTheme.typography.labelLarge)
        estado.formasPermitidas.forEach { forma ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(selected = f.formaJuridica == forma.codigo, role = Role.RadioButton,
                        onClick = { vm.editar("formaJuridica") { copy(formaJuridica = forma.codigo) } }),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = f.formaJuridica == forma.codigo, onClick = null)
                Text(forma.etiqueta, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 8.dp))
            }
        }
        if (estado.formasPermitidas.size == 1) {
            Text("Un autónomo no puede pasar a ser sociedad desde aquí: cambia el NIF y es otra empresa, que se registra de nuevo.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (estado.formasPermitidas.size == 2) {
            Text("Entre S.L. y S.A. (transformación de la sociedad) se conserva el NIF.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        e["formaJuridica"]?.let { TextoError(it) }

        CampoAdmin("Dirección fiscal", f.direccion, e["direccion"], mayusculas = true) { v -> vm.editar("direccion") { copy(direccion = v) } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CampoAdmin("Código postal", f.codigoPostal, e["codigoPostal"], Modifier.weight(0.4f), teclado = KeyboardType.Number) { v ->
                vm.editar("codigoPostal") { copy(codigoPostal = v.filter { it.isDigit() }.take(5)) }
            }
            CampoAdmin("Municipio", f.municipio, e["municipio"], Modifier.weight(0.6f), mayusculas = true, onCambio = vm::cambiarMunicipio)
        }
        if (estado.sugerencias.isNotEmpty() && !f.municipioDeLaLista) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            ) {
                estado.sugerencias.forEachIndexed { i, m ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        "${m.nombre} (${m.provincia})",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxWidth().clickable { vm.elegirMunicipio(m) }.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }
        CampoAdmin("Provincia", f.provincia, e["provincia"], soloLectura = f.municipioDeLaLista, mayusculas = true,
            ayuda = if (f.municipioDeLaLista) "Se rellena con el municipio elegido" else null) { v -> vm.editar("provincia") { copy(provincia = v) } }
    }
}

@Composable
private fun TarjetaFechaMotivo(estado: CambioFiscalUiState, vm: CambioFiscalViewModel) {
    val f = estado.formulario
    val e = estado.errores
    TarjetaAdmin(titulo = "Fecha y motivo", subtitulo = "Quedan registrados en el historial junto con tu nombre") {
        // Con calendario: solo deja elegir fechas posteriores al último cambio y como mucho un año vista
        CampoFecha(
            "Válido desde (dd/mm/aaaa)", f.validoDesde, { v -> vm.editar("validoDesde") { copy(validoDesde = v) } },
            e["validoDesde"], Modifier.fillMaxWidth(), ayuda = vm.ayudaFecha,
            minima = vm.primeraFechaValida, maxima = java.time.LocalDate.now().plusDays(365)
        )
        CampoAdmin("Motivo del cambio", f.motivo, e["motivo"], unaLinea = false,
            ayuda = "Por ejemplo: «Traslado del taller a la nave nueva»") { v -> vm.editar("motivo") { copy(motivo = v) } }
    }
}

@Composable
private fun BotonesPaso1(estado: CambioFiscalUiState, vm: CambioFiscalViewModel, onCancelar: () -> Unit) {
    estado.errorGeneral?.let { TextoError(it) }
    BotonPrincipal("Revisar el cambio", enviando = false, onClick = vm::continuar)
    OutlinedButton(onClick = onCancelar, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) { Text("Cancelar") }
}

/** Paso 2: antes y después, fecha y motivo, contraseña y confirmación. */
@Composable
private fun PasoConfirmar(estado: CambioFiscalUiState, vm: CambioFiscalViewModel) {
    val f = estado.formulario
    val e = estado.errores
    DisenoAdaptable { esTablet ->
        val resumen: @Composable () -> Unit = {
            TarjetaAdmin(titulo = "Qué cambia") {
                vm.diferencias().forEachIndexed { i, d ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(d.dato, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(d.antes, style = MaterialTheme.typography.bodyMedium, textDecoration = TextDecoration.LineThrough,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(d.despues, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("Válido desde", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(f.validoDesde, style = MaterialTheme.typography.bodyLarge)
                Text("Motivo", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(f.motivo.trim(), style = MaterialTheme.typography.bodyLarge)
            }
        }
        val confirmacion: @Composable () -> Unit = {
            TarjetaAdmin(titulo = "Confirma con tu contraseña", subtitulo = "Así nadie puede cambiar estos datos con tu sesión abierta") {
                CampoAdmin("Contraseña", f.password, e["password"], teclado = KeyboardType.Password, oculto = true) { v ->
                    vm.editar("password") { copy(password = v) }
                }
                Row(
                    Modifier.fillMaxWidth().clickable { vm.editar("confirmaDocumentacion") { copy(confirmado = !confirmado) } },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = f.confirmado, onCheckedChange = { v -> vm.editar("confirmaDocumentacion") { copy(confirmado = v) } })
                    Text("He comprobado que los datos coinciden con la escritura o el censo de Hacienda",
                        style = MaterialTheme.typography.bodyMedium)
                }
                e["confirmaDocumentacion"]?.let { TextoError(it) }
                estado.errorGeneral?.let { TextoError(it) }
                BotonPrincipal("Confirmar cambio", estado.enviando, vm::confirmar)
                OutlinedButton(onClick = vm::volverAEditar, enabled = !estado.enviando, shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()) { Text("Volver a editar") }
            }
        }
        if (esTablet) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) { resumen() }
                Column(Modifier.weight(1f)) { confirmacion() }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                resumen()
                confirmacion()
            }
        }
    }
}
