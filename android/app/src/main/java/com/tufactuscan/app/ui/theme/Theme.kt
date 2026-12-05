package com.tufactuscan.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/** Esquema de colores claro basado en la paleta de [Color.kt]. */
private val Esquema = lightColorScheme(
    primary = Indigo,
    onPrimary = Superficie,
    primaryContainer = IndigoSuave,
    onPrimaryContainer = IndigoOscuro,
    background = Fondo,
    onBackground = Tinta,
    surface = Superficie,
    onSurface = Tinta,
    onSurfaceVariant = TintaSuave,
    outline = BordeCampo,
    outlineVariant = Borde,
    error = ErrorRojo
)

/** Esquinas redondeadas de tarjetas y botones (10-16 dp, como en los bocetos). */
private val Formas = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp)
)

/**
 * Tema de TuFactuScan.
 *
 * Uso: envuelve todas las pantallas en MainActivity. Se usa siempre el tema
 * claro con la paleta corporativa (sin colores dinámicos del sistema), para
 * que la app tenga el mismo aspecto en cualquier dispositivo.
 */
@Composable
fun TuFactuScanTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Esquema,
        typography = Typography,
        shapes = Formas,
        content = content
    )
}
