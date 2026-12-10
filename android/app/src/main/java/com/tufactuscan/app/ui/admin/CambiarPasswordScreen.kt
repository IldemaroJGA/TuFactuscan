package com.tufactuscan.app.ui.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tufactuscan.app.ui.theme.PagadoFondo
import com.tufactuscan.app.ui.theme.PagadoTexto

/**
 * Pantalla «Cambiar contraseña» (cualquier usuario).
 *
 * Uso: se abre desde el menú del círculo del usuario; [onVolver] vuelve a los
 * documentos. Contraseña actual, nueva y repetirla. Al cambiarla se avisa y la
 * sesión sigue abierta.
 */
@Composable
fun CambiarPasswordScreen(viewModel: CambiarPasswordViewModel, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val e = estado.errores
    // Cada vez que se abre, el formulario empieza vacío
    LaunchedEffect(Unit) { viewModel.reiniciar() }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        CabeceraAdmin("Cambiar contraseña", "Documentos", onVolver)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TarjetaAdmin(
                titulo = "Tu contraseña",
                subtitulo = "Mínimo 8 caracteres, con al menos una letra y un número",
                modifier = Modifier.fillMaxWidth().widthIn(max = 640.dp)
            ) {
                CampoAdmin("Contraseña actual", estado.actual, e["passwordActual"], teclado = KeyboardType.Password, oculto = true,
                    onCambio = viewModel::cambiarActual)
                CampoAdmin("Nueva contraseña", estado.nueva, e["passwordNueva"], teclado = KeyboardType.Password, oculto = true,
                    onCambio = viewModel::cambiarNueva)
                CampoAdmin("Repite la nueva contraseña", estado.repetida, e["repetida"], teclado = KeyboardType.Password, oculto = true,
                    onCambio = viewModel::cambiarRepetida)
                if (estado.hecho) AvisoAdmin("Contraseña cambiada. Úsala la próxima vez que inicies sesión.", PagadoFondo, PagadoTexto)
                estado.errorGeneral?.let { TextoError(it) }
                BotonPrincipal("Cambiar contraseña", estado.enviando, viewModel::guardar)
            }
        }
    }
}
