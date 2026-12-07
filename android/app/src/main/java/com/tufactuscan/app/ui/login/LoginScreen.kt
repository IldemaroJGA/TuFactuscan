package com.tufactuscan.app.ui.login

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tufactuscan.app.ui.comun.DisenoAdaptable
import com.tufactuscan.app.ui.comun.Logo
import com.tufactuscan.app.ui.theme.Indigo
import com.tufactuscan.app.ui.theme.IndigoSuave

/**
 * Pantalla de inicio de sesión.
 *
 * Uso: se muestra cuando no hay sesión. Es adaptable, como en los bocetos:
 * - Tablet: dos columnas, con la presentación de la app a la izquierda y el
 *   formulario centrado en una tarjeta a la derecha.
 * - Móvil: cabecera de color arriba y la tarjeta del formulario debajo.
 * [onRegistrarse] abre el registro de clientes («¿No tienes cuenta? Regístrate»).
 */
@Composable
fun LoginScreen(viewModel: LoginViewModel, onRegistrarse: () -> Unit) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    DisenoAdaptable { esTablet ->
        if (esTablet) {
            Row(Modifier.fillMaxSize()) {
                PanelPresentacion(Modifier.weight(1f).fillMaxHeight())
                Box(
                    Modifier.weight(1f).fillMaxHeight().background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    FormularioLogin(estado, viewModel, onRegistrarse, Modifier.padding(32.dp))
                }
            }
        } else {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .verticalScroll(rememberScrollState())
                    .imePadding()
            ) {
                PanelPresentacion(Modifier.fillMaxWidth(), compacto = true)
                FormularioLogin(estado, viewModel, onRegistrarse, Modifier.padding(16.dp))
            }
        }
    }
}

/** Panel de color con el logo y el mensaje principal de la app. */
@Composable
private fun PanelPresentacion(modifier: Modifier, compacto: Boolean = false) {
    Column(
        modifier.background(Indigo).padding(if (compacto) 24.dp else 48.dp),
        verticalArrangement = Arrangement.spacedBy(if (compacto) 12.dp else 24.dp)
    ) {
        Logo(colorTexto = Color.White, colorScan = Color(0xFFC7D2FE))   // sobre el panel índigo
        Text(
            "Tus facturas y albaranes, digitalizados en segundos.",
            color = Color.White,
            style = if (compacto) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium
        )
        Text(
            "Escanea con la tablet, revisa los datos que extrae el OCR y consúltalo todo desde cualquier dispositivo.",
            color = IndigoSuave,
            style = MaterialTheme.typography.bodyLarge
        )
        if (!compacto) {
            Spacer(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Ventaja("OCR", "Datos leídos automáticamente", Modifier.weight(1f))
                Ventaja("Sin conexión", "Guarda y sincroniza después", Modifier.weight(1f))
                Ventaja("Seguro", "Datos aislados por empresa", Modifier.weight(1f))
            }
        }
    }
}

/** Pequeña tarjeta translúcida con una ventaja de la app. */
@Composable
private fun Ventaja(titulo: String, texto: String, modifier: Modifier) {
    Column(
        modifier
            .background(Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .padding(16.dp)
    ) {
        Text(titulo, color = Color.White, style = MaterialTheme.typography.titleMedium)
        Text(texto, color = IndigoSuave, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Tarjeta centrada con los campos de email y contraseña. */
@Composable
private fun FormularioLogin(estado: LoginUiState, viewModel: LoginViewModel, onRegistrarse: () -> Unit, modifier: Modifier) {
    Card(
        modifier = modifier.widthIn(max = 440.dp).fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Inicia sesión", style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            Text("Accede con la cuenta de tu empresa", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())

            OutlinedTextField(
                value = estado.email,
                onValueChange = viewModel::cambiarEmail,
                label = { Text("Correo electrónico") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = estado.password,
                onValueChange = viewModel::cambiarPassword,
                label = { Text("Contraseña") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { viewModel.iniciarSesion() }),
                modifier = Modifier.fillMaxWidth()
            )

            // Mensaje de error del servidor (credenciales incorrectas, sin conexión...)
            estado.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }

            Button(
                onClick = viewModel::iniciarSesion,
                enabled = estado.puedeEnviar,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                if (estado.cargando) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Text("Iniciar sesión")
                }
            }

            // Clientes nuevos: alta de la empresa y de su responsable
            androidx.compose.material3.TextButton(onClick = onRegistrarse, modifier = Modifier.fillMaxWidth()) {
                Text("¿No tienes cuenta? Regístrate")
            }
        }
    }
}
