package com.tufactuscan.app.ui.comun

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tufactuscan.app.R
import com.tufactuscan.app.ui.theme.Indigo
import com.tufactuscan.app.ui.theme.PagadoFondo
import com.tufactuscan.app.ui.theme.PagadoTexto
import com.tufactuscan.app.ui.theme.PendienteFondo
import com.tufactuscan.app.ui.theme.PendienteTexto
import com.tufactuscan.app.ui.theme.RevisadoFondo
import com.tufactuscan.app.ui.theme.RevisadoTexto

/**
 * Componentes visuales reutilizados en varias pantallas.
 */

/** Ancho a partir del cual se usa el diseño de dos columnas (tablet). */
val ANCHO_TABLET: Dp = 700.dp

/**
 * Decide el diseño según el ancho disponible.
 *
 * Uso: DisenoAdaptable { esTablet -> if (esTablet) DosColumnas() else UnaColumna() }
 * Así una misma pantalla sirve para tablet (prioritaria) y para móvil.
 */
@Composable
fun DisenoAdaptable(contenido: @Composable (esTablet: Boolean) -> Unit) {
    BoxWithConstraints {
        contenido(maxWidth >= ANCHO_TABLET)
    }
}

/**
 * Logotipo de la app: el icono (propuesta A+B · 2 «Tinta») y el nombre.
 *
 * Uso: Logo() en la barra superior; sobre un fondo de color, como el panel
 * índigo del login: Logo(colorTexto = Color.White, colorScan = IndigoClaro).
 * El nombre se escribe Tu (normal) + Factu (negrita) + Scan (negrita y en
 * color), igual que en el logotipo de la memoria.
 */
@Composable
fun Logo(
    colorTexto: Color = MaterialTheme.colorScheme.onBackground,
    colorScan: Color = Indigo
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(
            painter = painterResource(R.drawable.logo_tufactuscan),
            contentDescription = null,   // decorativo: el nombre ya va escrito al lado
            modifier = Modifier.size(34.dp)
        )
        Box(Modifier.width(10.dp))
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Medium)) { append("Tu") }
                withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append("Factu") }
                withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, color = colorScan)) { append("Scan") }
            },
            color = colorTexto,
            fontSize = 18.sp,
            maxLines = 1
        )
    }
}

/** Etiqueta de color con el estado de un documento (Pendiente, Revisado, Pagado). */
@Composable
fun EtiquetaEstado(estado: String) {
    val (fondo, texto, nombre) = when (estado) {
        "PAGADO" -> Triple(PagadoFondo, PagadoTexto, "Pagado")
        "REVISADO" -> Triple(RevisadoFondo, RevisadoTexto, "Revisado")
        else -> Triple(PendienteFondo, PendienteTexto, "Pendiente")
    }
    Text(
        text = nombre,
        color = texto,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier
            .background(fondo, RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 3.dp)
    )
}
