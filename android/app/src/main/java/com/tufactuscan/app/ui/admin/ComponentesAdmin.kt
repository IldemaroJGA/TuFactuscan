package com.tufactuscan.app.ui.admin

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.tufactuscan.app.ui.theme.PendienteFondo
import com.tufactuscan.app.ui.theme.PendienteTexto

/**
 * Pantallas de administración que se abren desde el menú del círculo del usuario.
 *
 * Uso: [soloAdmin] decide quién las ve en el menú (el backend también lo
 * impide: un empleado recibe 403). Datos de la empresa y Usuarios son solo
 * del administrador; Proveedores y Cambiar contraseña, de todos.
 */
enum class PantallaAdmin(val titulo: String, val soloAdmin: Boolean) {
    USUARIOS("Usuarios", true),
    EMPRESA("Datos de la empresa", true),
    PROVEEDORES("Proveedores", false),
    PASSWORD("Cambiar contraseña", false)
}

/**
 * Componentes comunes de las pantallas de administración, con el mismo estilo
 * que el resto de la app (tarjetas redondeadas, estilo Microsoft 365).
 */

/** Cabecera: «← Volver a…» y el título. [accion] (opcional) va a la derecha del título. */
@Composable
fun CabeceraAdmin(
    titulo: String,
    textoVolver: String?,
    onVolver: (() -> Unit)?,
    accion: (@Composable () -> Unit)? = null
) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp)) {
        if (onVolver != null && textoVolver != null) {
            Row(
                Modifier.clickable(onClick = onVolver).padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", modifier = Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.primary)
                Text(textoVolver, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(titulo, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            accion?.invoke()
        }
    }
}

/** Tarjeta blanca con título opcional y subtítulo opcional. */
@Composable
fun TarjetaAdmin(
    titulo: String? = null,
    subtitulo: String? = null,
    modifier: Modifier = Modifier.fillMaxWidth(),
    contenido: @Composable ColumnScope.() -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            titulo?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
            subtitulo?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            contenido()
        }
    }
}

/** Campo de texto de una línea con su error (o su ayuda) debajo. */
@Composable
fun CampoAdmin(
    etiqueta: String,
    valor: String,
    error: String?,
    modifier: Modifier = Modifier.fillMaxWidth(),
    teclado: KeyboardType = KeyboardType.Text,
    oculto: Boolean = false,
    soloLectura: Boolean = false,
    mayusculas: Boolean = false,
    ayuda: String? = null,
    unaLinea: Boolean = true,
    onCambio: (String) -> Unit
) {
    val textoAbajo = error ?: ayuda   // el error tiene prioridad sobre la ayuda
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        isError = error != null,
        supportingText = if (textoAbajo != null) { { Text(textoAbajo) } } else null,
        singleLine = unaLinea,
        minLines = if (unaLinea) 1 else 2,
        readOnly = soloLectura,
        enabled = !soloLectura,
        visualTransformation = if (oculto) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(
            keyboardType = teclado,
            capitalization = if (mayusculas) KeyboardCapitalization.Words else KeyboardCapitalization.None
        ),
        modifier = modifier
    )
}

/** Dato bloqueado (solo lectura) con su etiqueta y un candado: no se puede cambiar aquí. */
@Composable
fun DatoBloqueado(etiqueta: String, valor: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(etiqueta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(valor.ifBlank { "—" }, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.Lock, contentDescription = "Bloqueado",
                tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        }
    }
}

/** Botón principal a todo el ancho con indicador mientras se envía. */
@Composable
fun BotonPrincipal(texto: String, enviando: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier.fillMaxWidth()) {
    Button(
        onClick = onClick,
        enabled = !enviando,
        shape = MaterialTheme.shapes.small,
        modifier = modifier.height(48.dp)
    ) {
        if (enviando) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
        else Text(texto)
    }
}

/** Botón de una acción peligrosa (desactivar, borrar): borde y texto rojos. */
@Composable
fun BotonPeligro(texto: String, enabled: Boolean = true, onClick: () -> Unit) {
    androidx.compose.material3.OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.fillMaxWidth().height(48.dp)
    ) { Text(texto) }
}

/** Franja de aviso (naranja por defecto), como en los documentos. */
@Composable
fun AvisoAdmin(texto: String, fondo: Color = PendienteFondo, color: Color = PendienteTexto) {
    Text(
        texto, style = MaterialTheme.typography.bodyMedium, color = color,
        modifier = Modifier.fillMaxWidth().background(fondo, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

/** Texto de error en rojo (errores generales de un formulario). */
@Composable
fun TextoError(texto: String) {
    Text(texto, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
}

/** Diálogo de confirmación para las acciones que no se pueden deshacer fácilmente. */
@Composable
fun DialogoConfirmar(titulo: String, texto: String, textoConfirmar: String, onConfirmar: () -> Unit, onCancelar: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(titulo) },
        text = { Text(texto) },
        confirmButton = {
            Button(
                onClick = onConfirmar,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) { Text(textoConfirmar) }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } }
    )
}

/** Texto centrado en el panel derecho cuando no hay nada elegido (tablet horizontal). */
@Composable
fun PanelVacio(texto: String, modifier: Modifier) {
    Box(modifier.background(MaterialTheme.colorScheme.background).padding(24.dp), contentAlignment = Alignment.Center) {
        Text(texto, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Indicador de carga centrado. */
@Composable
fun Cargando(modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}
