package com.tufactuscan.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Paleta de TuFactuScan, la misma de los bocetos (estilo SaaS: Microsoft 365, Stripe).
 *
 * Uso: Theme.kt la asigna a los colores de Material 3; las pantallas usan
 * MaterialTheme.colorScheme o, para los estados, los colores de abajo.
 */
val Indigo = Color(0xFF4F46E5)        // color de acento (botones principales)
val IndigoOscuro = Color(0xFF3730A3)
val IndigoSuave = Color(0xFFEEF0FF)
val Tinta = Color(0xFF1A1F36)         // texto principal
val TintaSuave = Color(0xFF4F566B)    // texto secundario (contraste AA)
val Fondo = Color(0xFFF6F7F9)
val Superficie = Color(0xFFFFFFFF)
val Borde = Color(0xFFE3E6EA)
val BordeCampo = Color(0xFFCDD2D9)
val ErrorRojo = Color(0xFFB42318)

// Colores de los estados de un documento: fondo suave + texto oscuro
val PendienteFondo = Color(0xFFFFF4E5)
val PendienteTexto = Color(0xFF8A4B08)
val RevisadoFondo = IndigoSuave
val RevisadoTexto = IndigoOscuro
val PagadoFondo = Color(0xFFE7F7EE)
val PagadoTexto = Color(0xFF14632F)
