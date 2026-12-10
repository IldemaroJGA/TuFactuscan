package com.tufactuscan.app.ui.documentos

import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tufactuscan.app.data.local.EstadoSync
import com.tufactuscan.app.data.remote.dto.DocumentoResumenDto
import com.tufactuscan.app.data.sesion.Sesion
import com.tufactuscan.app.escaner.Captura
import com.tufactuscan.app.escaner.rememberEscaner
import com.tufactuscan.app.escaner.rememberSelectorPdf
import com.tufactuscan.app.ui.comun.EtiquetaEstado
import com.tufactuscan.app.ui.comun.Logo
import com.tufactuscan.app.ui.theme.IndigoOscuro
import com.tufactuscan.app.ui.theme.IndigoSuave
import com.tufactuscan.app.ui.theme.PendienteFondo
import com.tufactuscan.app.ui.theme.PendienteTexto
import com.tufactuscan.app.util.Formato
import kotlinx.coroutines.launch
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import com.tufactuscan.app.data.repositorio.ResumenDocumentos
import com.tufactuscan.app.ui.comun.ANCHO_TABLET
import com.tufactuscan.app.ui.comun.NavegacionDeslizante
import com.tufactuscan.app.ui.admin.PantallaAdmin
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.saveable.rememberSaveable

/**
 * Pantalla principal: listado de facturas y albaranes de la empresa.
 *
 * Uso: se muestra cuando hay sesión. Es adaptable, como en los bocetos:
 * - Tablet: la lista a la izquierda y el documento seleccionado a la derecha.
 * - Móvil: la lista; al tocar un documento, su detalle ocupa toda la pantalla
 *   (la flecha o el botón «atrás» del sistema vuelven a la lista).
 * [detalle] dibuja el detalle de un documento; lo aporta MainActivity, que es
 * quien crea los ViewModels. Su segundo parámetro es la acción de volver
 * (null en tablet, donde no hace falta). El botón «Escanear» abre un menú
 * con «Escanear documento» y «Subir PDF»; lo capturado se entrega a [onCaptura].
 *
 * Modo sin conexión: la lista sale de la copia del móvil. Arriba se indica
 * cuántos documentos faltan por enviar y, si la última descarga falló, un
 * aviso de que se están viendo los datos guardados. El botón de refrescar
 * vuelve a descargar los cambios del servidor.
 *
 * Administración: al tocar el círculo del usuario se abre un menú con
 * Usuarios y Datos de la empresa (solo administrador), Proveedores y Cambiar
 * contraseña. La pantalla elegida entra deslizándose por encima de los
 * documentos; [administracion] la dibuja (la aporta MainActivity, que crea
 * sus ViewModels) y recibe la acción de volver.
 */
@Composable
fun DocumentosScreen(
    viewModel: DocumentosViewModel,
    sesion: Sesion,
    onCaptura: (Captura) -> Unit,
    administracion: @Composable (pantalla: PantallaAdmin, onVolver: () -> Unit) -> Unit,
    detalle: @Composable (doc: DocumentoResumenDto, onVolver: (() -> Unit)?, modifier: Modifier) -> Unit
) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()
    val avisos = remember { SnackbarHostState() }
    val ambito = rememberCoroutineScope()
    val escanear = rememberEscaner(onCaptura = onCaptura, onError = { mensaje -> ambito.launch { avisos.showSnackbar(mensaje) } })
    val subirPdf = rememberSelectorPdf(onCaptura)
    // Pantalla de administración abierta (null = documentos); sobrevive al giro de pantalla
    var pantallaAdmin by rememberSaveable { mutableStateOf<PantallaAdmin?>(null) }

    // Mensajes temporales del ViewModel (p. ej. «Documento guardado»)
    LaunchedEffect(estado.aviso) {
        estado.aviso?.let {
            avisos.showSnackbar(it)
            viewModel.avisoMostrado()
        }
    }

    // Cerrar sesión con documentos sin enviar: se pide confirmación porque se perderían
    estado.confirmarCierre?.let { n ->
        AlertDialog(
            onDismissRequest = viewModel::cancelarCierreSesion,
            title = { Text("Documentos sin enviar") },
            text = {
                Text("Hay $n documento(s) guardado(s) en este dispositivo que aún no se han enviado al servidor. " +
                    "Si cierras sesión se borrarán. Espera a tener conexión para enviarlos.")
            },
            confirmButton = { Button(onClick = viewModel::confirmarCierreSesion) { Text("Cerrar sesión y borrar") } },
            dismissButton = { TextButton(onClick = viewModel::cancelarCierreSesion) { Text("Cancelar") } }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(avisos) },
        containerColor = MaterialTheme.colorScheme.background
    ) { relleno ->
        Column(Modifier.padding(relleno).fillMaxSize()) {
            BarraSuperior(sesion, onCerrarSesion = viewModel::cerrarSesion, onAbrir = { pantallaAdmin = it })
            // El botón «atrás» del sistema cierra la pantalla de administración (las fichas
            // de dentro, compuestas después, tienen prioridad mientras están abiertas)
            BackHandler(enabled = pantallaAdmin != null) { pantallaAdmin = null }
            NavegacionDeslizante(
                seleccionado = pantallaAdmin,
                clave = { it },
                onVolver = { pantallaAdmin = null },
                detalle = { p -> administracion(p, { pantallaAdmin = null }) },
                lista = { ContenidoDocumentos(estado, viewModel, pantallaAdmin == null, escanear, subirPdf, detalle) }
            )
        }
    }
}

/** Lista y detalle de los documentos (lo que hay bajo la barra superior). */
@Composable
private fun ContenidoDocumentos(
    estado: DocumentosUiState,
    viewModel: DocumentosViewModel,
    visible: Boolean,
    escanear: () -> Unit,
    subirPdf: () -> Unit,
    detalle: @Composable (doc: DocumentoResumenDto, onVolver: (() -> Unit)?, modifier: Modifier) -> Unit
) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                // Dos columnas solo en tablet horizontal; en tablet vertical y en móvil, lista y detalle se deslizan
                val dosColumnas = maxWidth >= ANCHO_TABLET && maxWidth > maxHeight
                val seleccionado = estado.seleccionado
                val panelLista: @Composable (Modifier) -> Unit = { m ->
                    PanelLista(estado, viewModel, onEscanear = escanear, onSubirPdf = subirPdf, modifier = m)
                }
                if (dosColumnas) {
                    Row(Modifier.fillMaxSize()) {
                        panelLista(Modifier.width(440.dp).fillMaxHeight())
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        if (seleccionado != null) {
                            detalle(seleccionado, null, Modifier.weight(1f).fillMaxHeight())
                        } else {
                            Box(Modifier.weight(1f).fillMaxHeight()) {
                                Centrado {
                                    Text("Selecciona un documento de la lista para ver su detalle",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                } else {
                    // El botón «atrás» del sistema cierra el detalle en lugar de salir de la app
                    BackHandler(enabled = seleccionado != null && visible) { viewModel.seleccionar(null) }
                    NavegacionDeslizante(
                        seleccionado = seleccionado,
                        clave = { it.uuid },
                        onVolver = { viewModel.seleccionar(null) },
                        lista = { panelLista(Modifier.fillMaxSize()) },
                        detalle = { doc -> detalle(doc, { viewModel.seleccionar(null) }, Modifier.fillMaxSize()) }
                    )
                }
            }
}

/**
 * Barra superior estilo Microsoft 365: logo, empresa, usuario y salir.
 * Escanear está abajo, en el panel de documentos. Al tocar el círculo del
 * usuario se abre su menú con las pantallas de administración que le
 * corresponden según su rol (las de solo administrador no las ve un empleado).
 */
@Composable
private fun BarraSuperior(sesion: Sesion, onCerrarSesion: () -> Unit, onAbrir: (PantallaAdmin) -> Unit) {
    var menuAbierto by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Logo()
        Text(
            sesion.empresaNombre,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        // Iniciales del usuario en un círculo; al tocarlo se abre su menú
        Box {
            Box(
                Modifier
                    .size(36.dp)
                    .background(MaterialTheme.colorScheme.onBackground, CircleShape)
                    .clickable { menuAbierto = true },
                contentAlignment = Alignment.Center
            ) {
                Text(iniciales(sesion.nombre), color = Color.White, style = MaterialTheme.typography.labelMedium)
            }
            DropdownMenu(expanded = menuAbierto, onDismissRequest = { menuAbierto = false }) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(sesion.nombre, style = MaterialTheme.typography.titleMedium)
                    Text(if (sesion.esAdmin) "Administrador" else "Empleado",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                PantallaAdmin.entries.filter { sesion.esAdmin || !it.soloAdmin }.forEach { pantalla ->
                    DropdownMenuItem(
                        text = { Text(pantalla.titulo) },
                        leadingIcon = { Icon(iconoDe(pantalla), contentDescription = null) },
                        onClick = {
                            menuAbierto = false
                            onAbrir(pantalla)
                        }
                    )
                }
            }
        }
        // Cerrar sesión: icono estándar de "salir" (ocupa menos que el texto y no se corta en móvil).
        // contentDescription lo lee TalkBack para usuarios con lector de pantalla.
        IconButton(onClick = onCerrarSesion) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                contentDescription = "Cerrar sesión",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/**
 * Panel de documentos: buscador, filtros, la lista y, al final, el «Resumen».
 * Abajo, fijos y siempre visibles, los botones «Escanear documento» y
 * «Subir PDF» (la acción principal de la app).
 */
@Composable
private fun PanelLista(
    estado: DocumentosUiState,
    viewModel: DocumentosViewModel,
    onEscanear: () -> Unit,
    onSubirPdf: () -> Unit,
    modifier: Modifier
) {
    Column(modifier.background(MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Documentos", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text("${estado.documentos.size} en total", style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                // Sincronizar ahora: envía lo pendiente y descarga los cambios (con indicador mientras tanto)
                Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                    if (estado.cargando) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    else IconButton(onClick = viewModel::cargar) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Sincronizar con el servidor",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (!estado.conectado) {
                Aviso(
                    "Sin conexión. Puedes consultar y escanear; lo guardado se enviará al recuperar la conexión.",
                    MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (estado.sinEnviar > 0) {
                Aviso(
                    if (estado.cargando) "Enviando ${estado.sinEnviar} documento(s) al servidor…"
                    else "${estado.sinEnviar} documento(s) guardado(s) en el dispositivo sin enviar",
                    PendienteFondo, PendienteTexto
                )
            }
            if (estado.error != null && estado.documentos.isNotEmpty() && estado.conectado) {
                Aviso(
                    "No se ha podido actualizar (${estado.error}). Se muestran los datos guardados en el dispositivo.",
                    MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedTextField(
                value = estado.busqueda,
                onValueChange = viewModel::cambiarBusqueda,
                placeholder = { Text("Buscar por número o proveedor") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            // En pantallas estrechas los filtros se desplazan en horizontal en lugar de partirse
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Filtro.entries.forEach { f ->
                    FilterChip(
                        selected = estado.filtro == f,
                        onClick = { viewModel.cambiarFiltro(f) },
                        label = { Text(f.etiqueta) }
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // La lista y el resumen se desplazan juntos; el resumen va siempre al final
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            when {
                estado.cargando && estado.documentos.isEmpty() -> item {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                estado.error != null && estado.documentos.isEmpty() -> item {
                    Column(
                        Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(estado.error ?: "", color = MaterialTheme.colorScheme.error)
                        OutlinedButton(onClick = viewModel::cargar) { Text("Reintentar") }
                    }
                }
                estado.documentos.isEmpty() -> item {
                    Text("No hay documentos con estos filtros", color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(24.dp))
                }
                else -> items(estado.documentos, key = { it.uuid }) { doc ->
                    FilaDocumento(doc, seleccionado = doc.uuid == estado.seleccionado?.uuid) {
                        viewModel.seleccionar(doc)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            item(key = "resumen") { TarjetaResumen(estado.resumen) }
        }

        // Acción principal, fija abajo y siempre visible
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onEscanear, shape = MaterialTheme.shapes.small, modifier = Modifier.weight(1f).height(48.dp)) {
                Text("Escanear documento")
            }
            OutlinedButton(onClick = onSubirPdf, shape = MaterialTheme.shapes.small, modifier = Modifier.weight(1f).height(48.dp)) {
                Text("Subir PDF")
            }
        }
    }
}

/** Tarjeta «Resumen»: cuatro indicadores de toda la empresa (no dependen del filtro). */
@Composable
private fun TarjetaResumen(r: ResumenDocumentos) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Resumen", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Indicador("Pendiente de pago", Formato.euros(r.pendientePago), Modifier.weight(1f))
            Indicador("Documentos este mes", r.esteMes.toString(), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Indicador("Albaranes sin factura", r.albaranesSinFactura.toString(), Modifier.weight(1f))
            Indicador("Sin enviar", r.sinEnviar.toString(), Modifier.weight(1f))
        }
    }
}

@Composable
private fun Indicador(etiqueta: String, valor: String, modifier: Modifier) {
    Column(modifier.background(MaterialTheme.colorScheme.background, RoundedCornerShape(12.dp)).padding(12.dp)) {
        Text(etiqueta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(valor, style = MaterialTheme.typography.titleLarge, maxLines = 1)
    }
}

/** Una fila de la lista: icono de tipo, proveedor, número, fecha, total y estado. */
@Composable
private fun FilaDocumento(doc: DocumentoResumenDto, seleccionado: Boolean, onClick: () -> Unit) {
    val esFactura = doc.tipo == "FACTURA"
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (seleccionado) IndigoSuave.copy(alpha = 0.6f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.size(42.dp).background(
                if (esFactura) IndigoSuave else MaterialTheme.colorScheme.background, RoundedCornerShape(10.dp)
            ),
            contentAlignment = Alignment.Center
        ) {
            Text(if (esFactura) "FAC" else "ALB", style = MaterialTheme.typography.labelMedium,
                color = if (esFactura) IndigoOscuro else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.weight(1f)) {
            Text(doc.proveedorNombre ?: "Sin proveedor", style = MaterialTheme.typography.titleMedium,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${doc.numero ?: "Sin número"} · ${Formato.fecha(doc.fechaEmision)}",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(Formato.euros(doc.total), fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                EtiquetaEnvio(doc.estadoSync)
                EtiquetaEstado(doc.estado)
            }
        }
    }
}

/** Etiqueta «Sin enviar» o «Error al enviar» para los documentos que aún no están en el servidor. */
@Composable
private fun EtiquetaEnvio(estadoSync: String?) {
    val (texto, fondo, color) = when (estadoSync) {
        EstadoSync.PENDIENTE -> Triple("Sin enviar", PendienteFondo, PendienteTexto)
        EstadoSync.ERROR -> Triple("Error al enviar", MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer)
        else -> return
    }
    Text(
        texto, style = MaterialTheme.typography.labelMedium, color = color,
        modifier = Modifier.background(fondo, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp)
    )
}

/** Franja de aviso dentro del panel de la lista. */
@Composable
private fun Aviso(texto: String, fondo: Color, color: Color) {
    Text(
        texto, style = MaterialTheme.typography.bodyMedium, color = color,
        modifier = Modifier.fillMaxWidth().background(fondo, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

/** Centra su contenido en todo el espacio disponible. */
@Composable
private fun Centrado(contenido: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) { contenido() }
}

/** "Ildemaro Gotera" -> "IG". */
private fun iniciales(nombre: String): String =
    nombre.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "?" }

/** Icono de cada opción del menú del usuario. */
private fun iconoDe(pantalla: PantallaAdmin) = when (pantalla) {
    PantallaAdmin.USUARIOS -> Icons.Filled.Person
    PantallaAdmin.EMPRESA -> Icons.Filled.Home
    PantallaAdmin.PROVEEDORES -> Icons.AutoMirrored.Filled.List
    PantallaAdmin.PASSWORD -> Icons.Filled.Lock
}
