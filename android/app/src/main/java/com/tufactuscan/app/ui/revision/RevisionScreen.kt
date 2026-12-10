package com.tufactuscan.app.ui.revision

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tufactuscan.app.escaner.Origen
import com.tufactuscan.app.ui.comun.CampoFecha
import com.tufactuscan.app.ui.comun.DisenoAdaptable
import com.tufactuscan.app.ui.theme.PagadoTexto
import com.tufactuscan.app.ui.theme.PendienteTexto
import androidx.compose.foundation.layout.BoxWithConstraints
import com.tufactuscan.app.ui.comun.ANCHO_TABLET

/**
 * Pantalla de revisión: el usuario comprueba y corrige lo que ha leído el OCR.
 *
 * Uso: se abre tras escanear o elegir un PDF. Es adaptable, como en los bocetos:
 * - Tablet: el documento a la izquierda y el formulario a la derecha, para
 *   comparar de un vistazo lo que pone el papel con lo que se va a guardar.
 * - Tablet vertical: el formulario a todo el ancho y el documento al final, a
 *   todo el ancho, para que la hoja se vea grande y no quede hueco vacío.
 * - Móvil: el documento arriba (se puede ocultar) y el formulario debajo.
 * [onCerrar] vuelve al listado. Salir sin guardar pide confirmación.
 * [onGuardado] se llama cuando el documento ya está guardado en el dispositivo.
 */
@Composable
fun RevisionScreen(viewModel: RevisionViewModel, onCerrar: () -> Unit, onGuardado: () -> Unit) {
    val estado by viewModel.estado.collectAsStateWithLifecycle()

    // Guardado correctamente: se vuelve al listado, donde ya aparece el documento
    LaunchedEffect(estado.guardado) {
        if (estado.guardado) onGuardado()
    }
    val avisos = remember { SnackbarHostState() }
    var confirmarDescarte by remember { mutableStateOf(false) }

    // Si ya se están revisando datos, salir pide confirmación para no perderlos por error
    val pedirSalir: () -> Unit = {
        if (estado.fase == Fase.REVISANDO) {
            confirmarDescarte = true
        } else {
            onCerrar()
        }
    }
    BackHandler(onBack = pedirSalir)

    LaunchedEffect(estado.aviso) {
        estado.aviso?.let {
            avisos.showSnackbar(it)
            viewModel.avisoMostrado()
        }
    }

    // La factura no parece de tu empresa: quien la escanea debe comprobarla y confirmar
    estado.confirmarAvisos?.let { avisos ->
        AlertDialog(
            onDismissRequest = viewModel::cancelarGuardado,
            title = { Text("Comprueba el documento") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Este documento tiene avisos sin resolver:")
                    avisos.forEach { Text("• $it") }
                    Text("¿Has comprobado el documento y quieres guardarlo igualmente?")
                }
            },
            confirmButton = { Button(onClick = viewModel::confirmarGuardado) { Text("Guardar igualmente") } },
            dismissButton = { TextButton(onClick = viewModel::cancelarGuardado) { Text("Revisar") } }
        )
    }

    if (confirmarDescarte) {
        AlertDialog(
            onDismissRequest = { confirmarDescarte = false },
            title = { Text("Descartar documento") },
            text = { Text("¿Salir sin guardar? Se perderán el escaneo y los datos revisados.") },
            confirmButton = { Button(onClick = { confirmarDescarte = false; onCerrar() }) { Text("Descartar") } },
            dismissButton = { TextButton(onClick = { confirmarDescarte = false }) { Text("Seguir revisando") } }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(avisos) },
        containerColor = MaterialTheme.colorScheme.background
    ) { relleno ->
        Column(Modifier.padding(relleno).fillMaxSize()) {
            BarraRevision(
                origen = estado.origen,
                corrigiendo = estado.corrigiendo,
                guardarActivo = estado.fase == Fase.REVISANDO && !estado.guardando && !estado.guardado,
                onSalir = pedirSalir,
                onGuardar = viewModel::guardar
            )
            when (estado.fase) {
                Fase.PROCESANDO -> Centrado {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        CircularProgressIndicator()
                        Text("Leyendo el documento…", style = MaterialTheme.typography.titleMedium)
                        Text("El texto se reconoce en el propio dispositivo", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Fase.ERROR -> Centrado {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(estado.mensajeError ?: "No se ha podido leer el documento", color = MaterialTheme.colorScheme.error)
                        Button(onClick = onCerrar) { Text("Volver") }
                    }
                }
                Fase.REVISANDO -> BoxWithConstraints(Modifier.fillMaxSize()) {
                    val esTablet = maxWidth >= ANCHO_TABLET
                    val vertical = maxHeight > maxWidth
                    if (esTablet && vertical) {
                        // Tablet vertical: formulario a todo el ancho y, al final, el documento a todo el ancho
                        Column(
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            FormularioRevision(estado, viewModel, esTablet = true)
                            DocumentoAlFinal(estado.paginas)
                        }
                    } else if (esTablet) {
                        Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            PanelPaginas(estado.paginas, Modifier.weight(0.45f).fillMaxHeight())
                            Column(
                                Modifier.weight(0.55f).fillMaxHeight().verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                FormularioRevision(estado, viewModel, esTablet = true)
                            }
                        }
                    } else {
                        Column(
                            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PaginasPlegables(estado.paginas)
                            FormularioRevision(estado, viewModel, esTablet = false)
                        }
                    }
                }
            }
        }
    }
}

/** Barra superior: cerrar, título y botón Guardar. */
@Composable
private fun BarraRevision(origen: Origen, corrigiendo: Boolean, guardarActivo: Boolean, onSalir: () -> Unit, onGuardar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        IconButton(onClick = onSalir) { Icon(Icons.Filled.Close, contentDescription = "Salir sin guardar") }
        Column(Modifier.weight(1f)) {
            Text(if (corrigiendo) "Corregir documento" else "Revisar documento", style = MaterialTheme.typography.titleMedium)
            Text(
                when {
                    corrigiendo -> "Corrige lo marcado en rojo · al guardar se volverá a enviar"
                    origen == Origen.PDF -> "PDF subido · comprueba los datos leídos"
                    else -> "Escaneado · comprueba los datos leídos"
                },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Button(onClick = onGuardar, enabled = guardarActivo, shape = MaterialTheme.shapes.small) { Text("Guardar") }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

// ------------------------------------------------------------------ imagen del documento

/** Tablet: todas las páginas, una debajo de otra, en una tarjeta con desplazamiento propio. */
@Composable
private fun PanelPaginas(paginas: List<Bitmap>, modifier: Modifier) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        LazyColumn(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(paginas) { i, pagina ->
                Text("Página ${i + 1} de ${paginas.size}", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                ImagenPagina(pagina, "Página ${i + 1} del documento", Modifier.fillMaxWidth())
            }
        }
    }
}

/**
 * Tablet vertical: el documento original al final del formulario, a todo el
 * ancho, con las páginas una debajo de otra (se ve mucho más grande que en
 * la columna estrecha y no deja huecos vacíos).
 */
@Composable
private fun DocumentoAlFinal(paginas: List<Bitmap>) {
    Tarjeta {
        Text("Documento original (${paginas.size} pág.)", style = MaterialTheme.typography.titleMedium)
        paginas.forEachIndexed { i, pagina ->
            if (paginas.size > 1) {
                Text("Página ${i + 1} de ${paginas.size}", style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            ImagenPagina(pagina, "Página ${i + 1} del documento", Modifier.fillMaxWidth())
        }
    }
}

/** Móvil: las páginas en fila con desplazamiento horizontal; se pueden ocultar para ganar espacio. */
@Composable
private fun PaginasPlegables(paginas: List<Bitmap>) {
    var visible by rememberSaveable { mutableStateOf(true) }
    Tarjeta {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Documento (${paginas.size} pág.)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = { visible = !visible }) { Text(if (visible) "Ocultar" else "Ver") }
        }
        if (visible) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                paginas.forEachIndexed { i, pagina ->
                    ImagenPagina(pagina, "Página ${i + 1} del documento", Modifier.heightIn(max = 300.dp))
                }
            }
        }
    }
}

@Composable
private fun ImagenPagina(pagina: Bitmap, descripcion: String, modifier: Modifier) {
    val imagen = remember(pagina) { pagina.asImageBitmap() }
    Image(bitmap = imagen, contentDescription = descripcion, contentScale = ContentScale.Fit, modifier = modifier)
}

// ------------------------------------------------------------------ formulario

/** Formulario con los datos extraídos, agrupado en tarjetas. */
@Composable
private fun FormularioRevision(estado: RevisionUiState, viewModel: RevisionViewModel, esTablet: Boolean) {
    val f = estado.formulario
    val e = estado.errores

    Tarjeta {
        Text("Tipo de documento", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = f.tipo == "FACTURA", onClick = { viewModel.editar { copy(tipo = "FACTURA") } }, label = { Text("Factura") })
            FilterChip(selected = f.tipo == "ALBARAN", onClick = { viewModel.editar { copy(tipo = "ALBARAN") } }, label = { Text("Albarán") })
        }
    }

    ClienteDeLaFactura(estado.cliente)

    Tarjeta {
        Text("Proveedor", style = MaterialTheme.typography.titleMedium)
        CampoTexto("NIF / CIF", f.nif, { v -> viewModel.editar { copy(nif = v) } }, e[Campo.NIF], Modifier.fillMaxWidth())
        EstadoDelProveedor(estado.proveedor)
        if (estado.proveedor is EstadoProveedor.Nuevo || estado.proveedor is EstadoProveedor.NoComprobado) {
            CampoTexto("Nombre del proveedor", f.nombreProveedor, { v -> viewModel.editar { copy(nombreProveedor = v) } },
                e[Campo.PROVEEDOR], Modifier.fillMaxWidth())
        }
        // Si se han leído varios NIF (el del proveedor y el del cliente), se puede elegir otro
        val otros = estado.nifsDetectados.filter { it != RevisionViewModel.normalizarNif(f.nif) }
        if (otros.isNotEmpty()) {
            Text("Otros NIF leídos en el documento:", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                otros.forEach { nif -> AssistChip(onClick = { viewModel.elegirNif(nif) }, label = { Text(nif) }) }
            }
        }
    }

    Tarjeta {
        Text("Datos del documento", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CampoTexto("Número", f.numero, { v -> viewModel.editar { copy(numero = v) } }, e[Campo.NUMERO], Modifier.weight(1f))
            // Con calendario; una factura no puede tener fecha futura
            CampoFecha("Fecha (dd/mm/aaaa)", f.fecha, { v -> viewModel.editar { copy(fecha = v) } }, e[Campo.FECHA],
                Modifier.weight(1f), maxima = java.time.LocalDate.now())
        }
    }

    Tarjeta {
        Text("Importes", style = MaterialTheme.typography.titleMedium)
        val base: @Composable (Modifier) -> Unit = {
            CampoTexto("Base imponible", f.base, { v -> viewModel.editar { copy(base = v) } }, e[Campo.BASE], it, KeyboardType.Decimal)
        }
        val iva: @Composable (Modifier) -> Unit = {
            CampoTexto("IVA", f.iva, { v -> viewModel.editar { copy(iva = v) } }, e[Campo.IVA], it, KeyboardType.Decimal)
        }
        val total: @Composable (Modifier) -> Unit = {
            CampoTexto("Total", f.total, { v -> viewModel.editar { copy(total = v) } }, e[Campo.TOTAL], it, KeyboardType.Decimal)
        }
        if (esTablet) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                base(Modifier.weight(1f)); iva(Modifier.weight(1f)); total(Modifier.weight(1f))
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { base(Modifier.weight(1f)); iva(Modifier.weight(1f)) }
            total(Modifier.fillMaxWidth())
        }
        viewModel.avisoCuadre(f)?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, color = PendienteTexto)
        }
    }

    Tarjeta {
        Text("Observaciones", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = f.observaciones,
            onValueChange = { v -> viewModel.editar { copy(observaciones = v.take(500)) } },
            placeholder = { Text("Opcional (máx. 500 caracteres)") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
    }

    TextoLeido(estado.textoOcr)
}

/**
 * Tarjeta «Cliente de la factura»: comprueba que el documento es de tu empresa
 * (su NIF y su domicilio fiscal aparecen en él). Verde si coincide; naranja si
 * no, para que quien escanea lo verifique antes de guardar.
 */
@Composable
private fun ClienteDeLaFactura(comprobacion: ComprobacionCliente?) {
    comprobacion ?: return
    Tarjeta {
        Text("Cliente de la factura", style = MaterialTheme.typography.titleMedium)
        if (comprobacion.nifEncontrado == null && comprobacion.domicilioEncontrado == null) {
            Text("No se pueden comprobar los datos de tu empresa: cierra sesión y vuelve a entrar para cargarlos.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            return@Tarjeta
        }
        val c = comprobacion.cliente
        LineaComprobacion(comprobacion.nifEncontrado,
            "Factura a nombre de tu empresa (NIF ${c.nif})",
            "El NIF de tu empresa (${c.nif}) no aparece en este documento")
        LineaComprobacion(comprobacion.domicilioEncontrado,
            "Domicilio fiscal correcto (${c.codigoPostal} ${c.municipio})",
            "El domicilio fiscal de tu empresa (${c.codigoPostal} ${c.municipio}) no aparece en este documento")
        if (comprobacion.avisos.isNotEmpty()) {
            Text("Comprueba el documento: puede no ser de tu empresa o el texto no se ha leído bien.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Una línea ✓ (verde) o ⚠ (naranja); no se muestra si no se ha podido comprobar. */
@Composable
private fun LineaComprobacion(correcto: Boolean?, textoOk: String, textoAviso: String) {
    when (correcto) {
        true -> Text("✓ $textoOk", style = MaterialTheme.typography.bodyLarge, color = PagadoTexto)
        false -> Text("⚠ $textoAviso", style = MaterialTheme.typography.bodyLarge, color = PendienteTexto)
        null -> Unit
    }
}

/** Línea bajo el NIF que dice si el proveedor ya existe, si es nuevo o si se está buscando. */
@Composable
private fun EstadoDelProveedor(proveedor: EstadoProveedor) {
    when (proveedor) {
        EstadoProveedor.SinNif -> Text("Escribe un NIF válido para identificar al proveedor (opcional).",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        EstadoProveedor.Buscando -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Text("Buscando proveedor…", style = MaterialTheme.typography.bodyMedium)
        }
        is EstadoProveedor.Encontrado -> Text("✓ ${proveedor.proveedor.nombre}",
            style = MaterialTheme.typography.titleMedium, color = PagadoTexto)
        EstadoProveedor.Nuevo -> Text("Proveedor nuevo: se dará de alta al guardar.",
            style = MaterialTheme.typography.bodyMedium, color = PendienteTexto)
        is EstadoProveedor.NoComprobado -> Text("No se ha podido comprobar el proveedor: ${proveedor.mensaje}",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
    }
}

/** Texto completo que ha leído el OCR, plegado por defecto. Útil para copiar algo que no se ha extraído. */
@Composable
private fun TextoLeido(texto: String) {
    var abierto by rememberSaveable { mutableStateOf(false) }
    Tarjeta {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Texto leído por el OCR", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = { abierto = !abierto }) { Text(if (abierto) "Ocultar" else "Ver") }
        }
        if (abierto) {
            Text(texto.ifBlank { "(sin texto)" }, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

// ------------------------------------------------------------------ piezas comunes

/** Campo de texto de una línea con su error debajo. */
@Composable
private fun CampoTexto(
    etiqueta: String,
    valor: String,
    onCambio: (String) -> Unit,
    error: String?,
    modifier: Modifier,
    teclado: KeyboardType = KeyboardType.Text
) {
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        isError = error != null,
        supportingText = if (error != null) { { Text(error) } } else null,
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = teclado),
        modifier = modifier
    )
}

/** Tarjeta blanca con bordes redondeados, como en el resto de la app. */
@Composable
private fun Tarjeta(contenido: @Composable ColumnScope.() -> Unit) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = contenido)
    }
}

@Composable
private fun Centrado(contenido: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) { contenido() }
}

