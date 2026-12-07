package com.tufactuscan.app.ui.registro

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tufactuscan.app.ui.comun.DisenoAdaptable
import com.tufactuscan.app.ui.comun.Logo

/**
 * Pantalla de registro de clientes: el responsable da de alta su empresa.
 *
 * Uso: se abre desde el login («¿No tienes cuenta? Regístrate»); [onVolver]
 * vuelve al login. Tiene dos secciones, como en la maqueta validada:
 * 1. Responsable de la empresa: tipo de empresa (botones de opción), cargo
 *    (según el tipo), nombre, apellidos, correo de acceso y contraseña.
 * 2. Datos de la empresa: deben coincidir con los datos de cliente de las
 *    facturas (razón social, identificador, correo, domicilio fiscal y teléfono).
 * En tablet las secciones van en dos columnas; en móvil, una debajo de otra.
 * Al registrarse se entra directamente (MainActivity cambia de pantalla sola).
 */
@Composable
fun RegistroScreen(viewModel: RegistroViewModel, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    var verPrivacidad by remember { mutableStateOf(false) }
    BackHandler(onBack = onVolver)

    if (verPrivacidad) DialogoPrivacidad { verPrivacidad = false }

    DisenoAdaptable { esTablet ->
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(if (esTablet) 24.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Cabecera(onVolver)
            if (esTablet) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(Modifier.weight(1f)) { SeccionResponsable(estado, viewModel) }
                    Column(Modifier.weight(1f)) { SeccionEmpresa(estado, viewModel) }
                }
            } else {
                SeccionResponsable(estado, viewModel)
                SeccionEmpresa(estado, viewModel)
            }
            PiePrivacidadYEnvio(estado, viewModel, onVerPrivacidad = { verPrivacidad = true })
            TextButton(onClick = onVolver, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("¿Ya tienes cuenta? Inicia sesión")
            }
        }
    }
}

@Composable
private fun Cabecera(onVolver: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        IconButton(onClick = onVolver) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver al inicio de sesión") }
        Logo()
    }
    Column {
        Text("Crear cuenta", style = MaterialTheme.typography.headlineSmall)
        Text("Registra tu empresa en TuFactuScan", style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ------------------------------------------------------------------ 1. responsable

@Composable
private fun SeccionResponsable(estado: RegistroUiState, vm: RegistroViewModel) {
    val f = estado.formulario
    val e = estado.errores
    Tarjeta("1. Responsable de la empresa", "Será el administrador de la cuenta") {
        Text("Tipo de empresa", style = MaterialTheme.typography.labelLarge)
        FormaJuridicaOpcion.entries.forEach { forma ->
            OpcionTipo(forma, seleccionada = f.forma == forma) { vm.elegirForma(forma) }
        }
        e["formaJuridica"]?.let { TextoError(it) }

        SelectorCargo(f.forma, f.cargo, e["cargo"]) { cargo -> vm.editar("cargo") { copy(cargo = cargo) } }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Campo("Nombre", f.nombre, e["nombre"], Modifier.weight(1f), mayusculas = true) { v -> vm.editar("nombre") { copy(nombre = v) } }
            Campo("Apellidos", f.apellidos, e["apellidos"], Modifier.weight(1f), mayusculas = true) { v -> vm.editar("apellidos") { copy(apellidos = v) } }
        }
        Campo("Correo electrónico (para iniciar sesión)", f.email, e["email"], Modifier.fillMaxWidth(),
            teclado = KeyboardType.Email, onCambio = vm::cambiarEmail)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Campo("Contraseña", f.password, e["password"], Modifier.weight(1f), teclado = KeyboardType.Password, oculto = true) { v ->
                vm.editar("password") { copy(password = v) }
            }
            Campo("Repetir contraseña", f.passwordConfirmacion, e["passwordConfirmacion"], Modifier.weight(1f),
                teclado = KeyboardType.Password, oculto = true) { v -> vm.editar("passwordConfirmacion") { copy(passwordConfirmacion = v) } }
        }
        Text("Mínimo 8 caracteres, con al menos una letra y un número.", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Botón de opción de un tipo de empresa, con su línea de ayuda. Toda la fila se puede tocar. */
@Composable
private fun OpcionTipo(forma: FormaJuridicaOpcion, seleccionada: Boolean, onElegir: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(
                if (seleccionada) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else Color.Transparent,
                RoundedCornerShape(10.dp)
            )
            .selectable(selected = seleccionada, onClick = onElegir, role = Role.RadioButton)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = seleccionada, onClick = null)
        Column(Modifier.padding(start = 8.dp)) {
            Text(forma.etiqueta, style = MaterialTheme.typography.bodyLarge)
            Text(forma.ayuda, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Desplegable de cargo: solo muestra los cargos del tipo de empresa elegido. */
@Composable
private fun SelectorCargo(forma: FormaJuridicaOpcion?, cargo: CargoOpcion?, error: String?, onElegir: (CargoOpcion) -> Unit) {
    var abierto by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = cargo?.etiqueta ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text("Cargo en la empresa") },
            placeholder = { Text(if (forma == null) "Elige primero el tipo de empresa" else "Elige tu cargo") },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
            isError = error != null,
            supportingText = if (error != null) { { Text(error) } } else null,
            modifier = Modifier.fillMaxWidth()
        )
        // Capa transparente encima del campo para abrir el menú al tocarlo
        Box(Modifier.matchParentSize().clickable(enabled = forma != null) { abierto = true })
        DropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            forma?.cargos?.forEach { opcion ->
                DropdownMenuItem(text = { Text(opcion.etiqueta) }, onClick = { abierto = false; onElegir(opcion) })
            }
        }
    }
}

// ------------------------------------------------------------------ 2. empresa

@Composable
private fun SeccionEmpresa(estado: RegistroUiState, vm: RegistroViewModel) {
    val f = estado.formulario
    val e = estado.errores
    Tarjeta("2. Datos de la empresa", "Deben coincidir con los datos de cliente de tus facturas") {
        Campo(f.forma?.etiquetaRazonSocial ?: "Razón social", f.razonSocial, e["razonSocial"], Modifier.fillMaxWidth(),
            mayusculas = true) { v -> vm.editar("razonSocial") { copy(razonSocial = v) } }
        Campo("Nombre comercial (opcional)", f.nombreComercial, e["nombreComercial"], Modifier.fillMaxWidth(),
            mayusculas = true) { v -> vm.editar("nombreComercial") { copy(nombreComercial = v) } }
        Campo(
            f.forma?.etiquetaIdentificador ?: "DNI, NIE o CIF", f.nif, e["nif"],
            Modifier.fillMaxWidth().onFocusChanged { if (!it.isFocused) vm.comprobarIdentificador() },
            ejemplo = f.forma?.ejemploIdentificador, todoMayusculas = true
        ) { v -> vm.editar("nif") { copy(nif = v.uppercase()) } }

        Campo("Correo de la empresa", f.emailEmpresa, e["emailEmpresa"], Modifier.fillMaxWidth(),
            teclado = KeyboardType.Email, soloLectura = f.mismoCorreo) { v -> vm.editar("emailEmpresa") { copy(emailEmpresa = v) } }
        Row(Modifier.fillMaxWidth().clickable { vm.cambiarMismoCorreo(!f.mismoCorreo) }, verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = f.mismoCorreo, onCheckedChange = vm::cambiarMismoCorreo)
            Text("Es el mismo correo de registro", style = MaterialTheme.typography.bodyMedium)
        }

        Campo("Dirección fiscal", f.direccion, e["direccion"], Modifier.fillMaxWidth(), mayusculas = true,
            ayuda = "Escríbela tal como aparece en tus facturas") { v -> vm.editar("direccion") { copy(direccion = v) } }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Campo("Código postal", f.codigoPostal, e["codigoPostal"], Modifier.weight(0.4f), teclado = KeyboardType.Number) { v ->
                vm.editar("codigoPostal") { copy(codigoPostal = v.filter { it.isDigit() }.take(5)) }
            }
            Campo("Municipio", f.municipio, e["municipio"], Modifier.weight(0.6f), mayusculas = true, onCambio = vm::cambiarMunicipio)
        }
        SugerenciasMunicipio(estado, vm)
        Campo(
            "Provincia", f.provincia, e["provincia"], Modifier.fillMaxWidth(), soloLectura = f.municipioDeLaLista,
            ayuda = if (f.municipioDeLaLista) "Se rellena con el municipio elegido" else null, mayusculas = true
        ) { v -> vm.editar("provincia") { copy(provincia = v) } }
        Campo("Teléfono", f.telefono, e["telefono"], Modifier.fillMaxWidth(), teclado = KeyboardType.Phone) { v ->
            vm.editar("telefono") { copy(telefono = v) }
        }
    }
}

/** Lista de municipios que coinciden con lo escrito (lista oficial del INE). */
@Composable
private fun SugerenciasMunicipio(estado: RegistroUiState, vm: RegistroViewModel) {
    if (estado.sugerencias.isEmpty() || estado.formulario.municipioDeLaLista) return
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

// ------------------------------------------------------------------ pie

@Composable
private fun PiePrivacidadYEnvio(estado: RegistroUiState, vm: RegistroViewModel, onVerPrivacidad: () -> Unit) {
    val f = estado.formulario
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = f.aceptaPrivacidad, onCheckedChange = { v -> vm.editar("aceptaPrivacidad") { copy(aceptaPrivacidad = v) } })
                Text("He leído y acepto la ", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "política de privacidad", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline,
                    modifier = Modifier.clickable(onClick = onVerPrivacidad)
                )
            }
            estado.errores["aceptaPrivacidad"]?.let { TextoError(it) }
            estado.errorGeneral?.let { TextoError(it) }
            Button(
                onClick = vm::registrar,
                enabled = !estado.enviando,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                if (estado.enviando) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                else Text("Crear cuenta")
            }
        }
    }
}

@Composable
private fun DialogoPrivacidad(onCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(TextoPrivacidad.TITULO) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextoPrivacidad.PARRAFOS.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
            }
        },
        confirmButton = { Button(onClick = onCerrar) { Text("Cerrar") } }
    )
}

// ------------------------------------------------------------------ piezas comunes

/** Tarjeta blanca con título y subtítulo, como el resto de la app. */
@Composable
private fun Tarjeta(titulo: String, subtitulo: String, contenido: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(titulo, style = MaterialTheme.typography.titleMedium)
            Text(subtitulo, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            contenido()
        }
    }
}

/** Campo de texto de una línea con su error (o su ayuda) debajo. */
@Composable
private fun Campo(
    etiqueta: String,
    valor: String,
    error: String?,
    modifier: Modifier,
    teclado: KeyboardType = KeyboardType.Text,
    oculto: Boolean = false,
    soloLectura: Boolean = false,
    mayusculas: Boolean = false,
    todoMayusculas: Boolean = false,
    ejemplo: String? = null,
    ayuda: String? = null,
    onCambio: (String) -> Unit
) {
    val textoAbajo = error ?: ayuda   // el error tiene prioridad sobre la ayuda
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        placeholder = if (ejemplo != null) { { Text(ejemplo) } } else null,
        isError = error != null,
        supportingText = if (textoAbajo != null) { { Text(textoAbajo) } } else null,
        singleLine = true,
        readOnly = soloLectura,
        visualTransformation = if (oculto) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = teclado,
            capitalization = when {
                todoMayusculas -> KeyboardCapitalization.Characters
                mayusculas -> KeyboardCapitalization.Words
                else -> KeyboardCapitalization.None
            }
        ),
        keyboardActions = KeyboardActions.Default,
        modifier = modifier
    )
}

@Composable
private fun TextoError(texto: String) {
    Text(texto, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
}
