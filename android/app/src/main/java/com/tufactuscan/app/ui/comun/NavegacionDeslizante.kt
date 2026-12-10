package com.tufactuscan.app.ui.comun

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tufactuscan.app.ui.theme.Tinta
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Duración y curva de la transición lateral (validadas en la maqueta). */
private val CURVA_DESLIZAR = CubicBezierEasing(0.22f, 0.9f, 0.25f, 1f)
private const val MS_DESLIZAR = 450

/** Texto del aviso que explica el gesto de volver. */
const val AYUDA_ARRASTRAR = "Arrastra hacia la derecha para volver"

/**
 * Navegación con deslizamiento lateral entre una pantalla base ([lista]) y
 * otra que se abre encima ([detalle]).
 *
 * Uso: NavegacionDeslizante(seleccionado = doc, clave = { it.uuid }, onVolver = ...,
 *      lista = { ... }, detalle = { doc -> ... })
 * - Al elegir algo ([seleccionado] deja de ser null), el detalle entra desde
 *   la derecha mientras la base se desplaza un poco a la izquierda y se oscurece.
 * - Al volver, el detalle sale hacia la derecha.
 * - También se puede volver arrastrando el detalle hacia la derecha: sigue al
 *   dedo y, si se suelta pasado un tercio, vuelve.
 * - Si hay [ayuda], un aviso temporal explica el gesto (aparece al terminar de
 *   entrar y se va a los 3 segundos); null para no mostrarlo.
 * [clave] identifica lo seleccionado (p. ej. el uuid): al cambiar, se anima de nuevo.
 * Se usa en los documentos y en todas las pantallas de administración.
 */
@Composable
fun <T : Any> NavegacionDeslizante(
    seleccionado: T?,
    clave: (T) -> Any,
    onVolver: () -> Unit,
    lista: @Composable () -> Unit,
    detalle: @Composable (T) -> Unit,
    ayuda: String? = AYUDA_ARRASTRAR
) {
    // 0 = detalle a la vista; 1 = detalle fuera, a la derecha
    val progreso = remember { Animatable(if (seleccionado != null) 0f else 1f) }
    // Lo que se dibuja; se conserva mientras sale para que la animación se vea completa
    var mostrado by remember { mutableStateOf(seleccionado) }
    var verAviso by remember { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()
    val animacion = tween<Float>(MS_DESLIZAR, easing = CURVA_DESLIZAR)
    val claveActual = seleccionado?.let(clave)

    LaunchedEffect(claveActual) {
        if (seleccionado != null) {
            mostrado = seleccionado
            progreso.animateTo(0f, animacion)
        } else {
            verAviso = false
            progreso.animateTo(1f, animacion)
            mostrado = null
        }
    }
    // Si lo abierto cambia de datos (p. ej. tras sincronizar), se muestran los nuevos
    LaunchedEffect(seleccionado) { if (seleccionado != null) mostrado = seleccionado }

    // Aviso informativo del gesto
    LaunchedEffect(claveActual) {
        verAviso = false
        if (seleccionado != null && ayuda != null) {
            delay(MS_DESLIZAR + 50L)
            verAviso = true
            delay(3000)
            verAviso = false
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val ancho = constraints.maxWidth.toFloat().coerceAtLeast(1f)

        Box(Modifier.fillMaxSize().graphicsLayer { translationX = -(1f - progreso.value) * ancho * 0.3f }) { lista() }

        val actual = mostrado
        if (actual != null) {
            // Velo que oscurece la base mientras el detalle está encima
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = (1f - progreso.value) * 0.25f)))
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = progreso.value * ancho * 1.05f
                        shadowElevation = 16.dp.toPx()
                    }
                    .background(MaterialTheme.colorScheme.background)
                    .pointerInput(clave(actual)) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                ambito.launch {
                                    if (progreso.value > 0.35f) {
                                        progreso.animateTo(1f, animacion)
                                        onVolver()
                                    } else progreso.animateTo(0f, animacion)
                                }
                            },
                            onDragCancel = { ambito.launch { progreso.animateTo(0f, animacion) } }
                        ) { cambio, desplazamiento ->
                            cambio.consume()
                            verAviso = false
                            ambito.launch { progreso.snapTo((progreso.value + desplazamiento / ancho).coerceIn(0f, 1f)) }
                        }
                    }
            ) { detalle(actual) }

            if (ayuda != null) {
                AnimatedVisibility(
                    visible = verAviso,
                    enter = fadeIn(tween(400)) + slideInVertically(tween(400)) { it / 2 },
                    exit = fadeOut(tween(400)),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp)
                ) {
                    Row(
                        Modifier.background(Tinta.copy(alpha = 0.92f), RoundedCornerShape(20.dp)).padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Text(ayuda, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

/**
 * Lista y ficha adaptables, igual que los documentos:
 * - Tablet horizontal: la lista a la izquierda ([anchoLista]) y la ficha a la
 *   derecha (o [vacio] si no hay nada elegido).
 * - Tablet vertical y móvil: la ficha se desliza encima de la lista
 *   ([NavegacionDeslizante]) y el botón «atrás» del sistema la cierra.
 *
 * Uso: en Usuarios y Proveedores. [detalle] recibe lo elegido, la acción de
 * volver (null en dos columnas, donde no hace falta) y el modificador.
 */
@Composable
fun <T : Any> ListaDetalle(
    seleccionado: T?,
    clave: (T) -> Any,
    onVolver: () -> Unit,
    lista: @Composable (Modifier) -> Unit,
    detalle: @Composable (T, (() -> Unit)?, Modifier) -> Unit,
    vacio: @Composable (Modifier) -> Unit,
    anchoLista: Dp = 440.dp
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val dosColumnas = maxWidth >= ANCHO_TABLET && maxWidth > maxHeight
        if (dosColumnas) {
            Row(Modifier.fillMaxSize()) {
                lista(Modifier.width(anchoLista).fillMaxHeight())
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                if (seleccionado != null) detalle(seleccionado, null, Modifier.weight(1f).fillMaxHeight())
                else vacio(Modifier.weight(1f).fillMaxHeight())
            }
        } else {
            BackHandler(enabled = seleccionado != null, onBack = onVolver)
            NavegacionDeslizante(
                seleccionado = seleccionado,
                clave = clave,
                onVolver = onVolver,
                lista = { lista(Modifier.fillMaxSize()) },
                detalle = { elegido -> detalle(elegido, onVolver, Modifier.fillMaxSize()) },
                ayuda = null   // dentro de una pantalla ya abierta no se repite el aviso
            )
        }
    }
}
