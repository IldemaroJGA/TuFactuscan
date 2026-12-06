package com.tufactuscan.app.ocr

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.Normalizer
import java.time.LocalDate

/** Datos que el OCR ha encontrado en el documento. Lo que no encuentra queda a null. */
data class DatosExtraidos(
    val tipo: String,                   // "FACTURA" o "ALBARAN"
    val nif: String?,                   // NIF/CIF más probable del proveedor
    val nifsDetectados: List<String>,   // todos los NIF válidos leídos (puede salir también el del cliente)
    val nombreProveedor: String?,
    val numero: String?,
    val fecha: LocalDate?,
    val baseImponible: BigDecimal?,
    val cuotaIva: BigDecimal?,
    val total: BigDecimal?
)

/**
 * Saca los datos de una factura o un albarán español a partir del texto del OCR.
 *
 * Uso: ExtractorDatos.extraer(texto). Es Kotlin puro (sin Android), así que
 * se puede probar con pruebas unitarias. Funciona con reglas sencillas:
 * - NIF/CIF/NIE: formato y letra o dígito de control válidos.
 * - Número, fecha e importes: se buscan junto a sus etiquetas habituales
 *   ("Nº factura", "Fecha", "Base imponible", "IVA", "Total"), en la misma
 *   fila o en la siguiente.
 * - Si falta un importe, se calcula con los otros dos (total = base + IVA).
 * El usuario revisa siempre el resultado antes de guardarlo.
 */
object ExtractorDatos {

    fun extraer(texto: String, hoy: LocalDate = LocalDate.now()): DatosExtraidos {
        val originales = texto.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val filas = originales.map { sinTildes(it) }   // mismas posiciones, sin tildes, para buscar etiquetas

        val nifs = buscarNifs(filas.joinToString("\n"))
        val (base, iva, totalCalculado) = completarImportes(
            importeEtiquetado(filas, ::esFilaBase, ultima = false),
            importeEtiquetado(filas, ::esFilaIva, ultima = false),
            importeEtiquetado(filas, ::esFilaTotal, ultima = true)
        )
        // Si no hay etiqueta "Total" ni se puede calcular, se propone el mayor importe del documento
        val total = totalCalculado ?: mayorImporte(filas)
        return DatosExtraidos(
            tipo = detectarTipo(filas),
            nif = nifs.firstOrNull(),
            nifsDetectados = nifs,
            nombreProveedor = buscarNombreProveedor(originales, filas),
            numero = buscarNumero(filas),
            fecha = buscarFecha(filas, hoy),
            baseImponible = base,
            cuotaIva = iva,
            total = total
        )
    }

    // ---------------------------------------------------------------- tipo

    /** Mira el encabezado: si pone "albarán" o "nota de entrega" y no "factura", es un albarán. */
    private fun detectarTipo(filas: List<String>): String {
        val cabecera = filas.take(10).joinToString(" ").lowercase()
        val todo = filas.joinToString(" ").lowercase()
        val esAlbaran = Regex("albaran|nota de entrega")
        return when {
            "factura" in cabecera -> "FACTURA"
            esAlbaran.containsMatchIn(cabecera) -> "ALBARAN"
            "factura" in todo -> "FACTURA"
            esAlbaran.containsMatchIn(todo) -> "ALBARAN"
            else -> "FACTURA"
        }
    }

    // ---------------------------------------------------------------- NIF

    private val PATRON_NIF = Regex(
        "(?<![A-Z0-9])(?:ES)?([A-HJNPQRSUVW][-. ]?\\d{7}[-. ]?[0-9A-J]|\\d{8}[-. ]?[A-Z]|[XYZ][-. ]?\\d{7}[-. ]?[A-Z])(?![A-Z0-9])"
    )

    /** Todos los NIF/CIF/NIE válidos del texto, sin repetir y en orden de aparición. */
    fun buscarNifs(texto: String): List<String> =
        PATRON_NIF.findAll(texto.uppercase())
            .map { it.groupValues[1].replace(Regex("[-. ]"), "") }
            .filter { esNifValido(it) }
            .distinct()
            .toList()

    /**
     * Comprueba el dígito o letra de control de un DNI, NIE o CIF.
     * Uso: esNifValido("B12345674") -> true si el control cuadra.
     */
    fun esNifValido(nif: String): Boolean {
        val n = nif.uppercase().replace(Regex("[-. ]"), "")
        val letrasDni = "TRWAGMYFPDXBNJZSQVHLCKE"
        return when {
            Regex("\\d{8}[A-Z]").matches(n) ->
                letrasDni[n.substring(0, 8).toInt() % 23] == n[8]
            Regex("[XYZ]\\d{7}[A-Z]").matches(n) -> {
                val numero = ("XYZ".indexOf(n[0]).toString() + n.substring(1, 8)).toInt()
                letrasDni[numero % 23] == n[8]
            }
            Regex("[A-HJNPQRSUVW]\\d{7}[0-9A-J]").matches(n) -> {
                // CIF: suma de las cifras pares + suma de las cifras de (impar x 2)
                var suma = 0
                for (i in 1..7) {
                    val d = n[i].digitToInt()
                    suma += if (i % 2 == 0) d else (d * 2).let { it / 10 + it % 10 }
                }
                val control = (10 - suma % 10) % 10
                n[8] == control.digitToChar() || n[8] == "JABCDEFGHI"[control]
            }
            else -> false
        }
    }

    // ---------------------------------------------------------------- proveedor

    private val FORMA_SOCIAL = Regex("(?i)(\\bS\\.? ?L\\.?( ?U\\.?)?|\\bS\\.? ?A\\.?|S\\.? ?COOP\\.?|SOCIEDAD (LIMITADA|ANONIMA))(?=[\\s,.]|$)")
    private val PALABRAS_NO_NOMBRE = Regex("(?i)factura|albaran|fecha|cliente|nif|cif|tel|email|www|calle|c/|avda|total|pagina")

    /** Nombre del proveedor: la primera fila del encabezado con forma social (S.L., S.A.…) o, si no, la primera fila de texto. */
    private fun buscarNombreProveedor(originales: List<String>, filas: List<String>): String? {
        val cabecera = filas.take(8).indices
        val conFormaSocial = cabecera.firstOrNull { FORMA_SOCIAL.containsMatchIn(filas[it]) }
        val indice = conFormaSocial ?: cabecera.firstOrNull { i ->
            val f = filas[i]
            f.count { it.isLetter() } >= 4 && f.none { it.isDigit() } && !PALABRAS_NO_NOMBRE.containsMatchIn(f)
        } ?: return null
        // Se quita lo que venga detrás del nombre en la misma fila (NIF, dirección…)
        return originales[indice].split("   ").first().replace(PATRON_NIF, "").trim(' ', '-', ',', ':').takeIf { it.length >= 3 }
    }

    // ---------------------------------------------------------------- número

    private val PATRON_NUMERO = Regex(
        "(?i)(?<![a-z])(?:(?:n[º°o]\\.?|n\\. ?º|num\\.?|numero|factura|fra\\.?|albaran|nota de entrega|documento)\\s*(?:de\\s+)?){1,3}[:#.]?\\s*([A-Z0-9][A-Z0-9\\-/._]*)"
    )

    /** Número del documento: el código que va detrás de "Factura", "Nº", "Albarán"… y que contiene alguna cifra. */
    private fun buscarNumero(filas: List<String>): String? {
        for (fila in filas) {
            for (m in PATRON_NUMERO.findAll(fila)) {
                val candidato = m.groupValues[1].trimEnd('.', '-', '/', '_')
                val valido = candidato.length >= 3 &&
                    candidato.any { it.isDigit() } &&
                    !PATRON_FECHA.matches(candidato) &&
                    !esNifValido(candidato) &&
                    !PATRON_IMPORTE.matches(candidato)
                if (valido) return candidato
            }
        }
        return null
    }

    // ---------------------------------------------------------------- fecha

    private val PATRON_FECHA = Regex("(?<!\\d)(\\d{1,2})[/\\-.](\\d{1,2})[/\\-.](\\d{4}|\\d{2})(?!\\d)")
    private val MESES = listOf("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio",
        "agosto", "septiembre", "octubre", "noviembre", "diciembre")
    private val PATRON_FECHA_TEXTO = Regex("(?i)(\\d{1,2})\\s+de\\s+(${MESES.joinToString("|")})\\s+(?:de\\s+)?(\\d{4})")

    /**
     * Fecha de emisión: se prefiere la de la fila con "Fecha" (y no "vencimiento").
     * Se descartan fechas imposibles, futuras o de hace más de 10 años.
     */
    private fun buscarFecha(filas: List<String>, hoy: LocalDate): LocalDate? {
        fun fechasDe(fila: String): List<LocalDate> {
            val numericas = PATRON_FECHA.findAll(fila).mapNotNull { m ->
                val (d, mes, a) = m.destructured
                crearFecha(a.toInt().let { if (it < 100) it + 2000 else it }, mes.toInt(), d.toInt())
            }
            val textuales = PATRON_FECHA_TEXTO.findAll(fila).mapNotNull { m ->
                val (d, mes, a) = m.destructured
                crearFecha(a.toInt(), MESES.indexOf(mes.lowercase()) + 1, d.toInt())
            }
            return (numericas + textuales).filter { !it.isAfter(hoy) && it.isAfter(hoy.minusYears(10)) }.toList()
        }
        val conEtiqueta = filas.filter { val f = it.lowercase(); "fecha" in f && "venc" !in f }
        val sinVencimiento = filas.filter { "venc" !in it.lowercase() }
        return conEtiqueta.firstNotNullOfOrNull { fechasDe(it).firstOrNull() }
            ?: sinVencimiento.firstNotNullOfOrNull { fechasDe(it).firstOrNull() }
    }

    private fun crearFecha(anio: Int, mes: Int, dia: Int): LocalDate? =
        runCatching { LocalDate.of(anio, mes, dia) }.getOrNull()

    // ---------------------------------------------------------------- importes

    /** Importe con dos decimales: "1.234,56", "1234,56", "605.00"… No acepta porcentajes. */
    private val PATRON_IMPORTE = Regex("(?<![\\d.,])(\\d{1,3}(?:\\.\\d{3})+,\\d{2}|\\d{1,3}(?:,\\d{3})+\\.\\d{2}|\\d+[.,]\\d{2})(?![.,]?\\d)(?!\\s*%)")

    /**
     * Convierte un importe escrito a la española o a la inglesa en BigDecimal.
     * Uso: leerImporte("1.234,56") -> 1234.56; leerImporte("605") -> 605.00; leerImporte("abc") -> null.
     * Lo usa también la pantalla de revisión para leer lo que escribe el usuario.
     */
    fun leerImporte(texto: String): BigDecimal? {
        val t = texto.trim().removeSuffix("€").trim().replace(" ", "")
        if (!Regex("\\d[\\d.,]*").matches(t)) return null
        val normalizado = when {
            ',' in t && '.' in t ->
                if (t.lastIndexOf(',') > t.lastIndexOf('.')) t.replace(".", "").replace(',', '.') else t.replace(",", "")
            ',' in t -> t.replace(',', '.')
            else -> t
        }
        return normalizado.toBigDecimalOrNull()?.setScale(2, RoundingMode.HALF_UP)
    }

    private fun importesDe(fila: String): List<BigDecimal> =
        PATRON_IMPORTE.findAll(fila).mapNotNull { leerImporte(it.value) }.toList()

    private fun esFilaBase(f: String): Boolean {
        val t = f.lowercase()
        return "base imp" in t || "subtotal" in t || "importe neto" in t || Regex("\\bbase\\b").containsMatchIn(t)
    }

    private fun esFilaIva(f: String): Boolean {
        val t = f.lowercase()
        return Regex("\\b(i\\.?v\\.?a|cuota)\\b").containsMatchIn(t) && "base" !in t && "incl" !in t
    }

    private fun esFilaTotal(f: String): Boolean {
        val t = f.lowercase()
        return "total" in t && "subtotal" !in t && "base" !in t && (!esFilaIva(f) || "incl" in t)
    }

    /**
     * Busca la fila con la etiqueta y devuelve su último importe; si la fila
     * no tiene importe (el OCR puso el valor en la línea de abajo), el primero de la siguiente.
     */
    private fun importeEtiquetado(filas: List<String>, esEtiqueta: (String) -> Boolean, ultima: Boolean): BigDecimal? {
        val indices = filas.indices.filter { esEtiqueta(filas[it]) }
        val orden = if (ultima) indices.reversed() else indices
        for (i in orden) {
            importesDe(filas[i]).lastOrNull()?.let { return it }
            filas.getOrNull(i + 1)?.let { siguiente -> importesDe(siguiente).firstOrNull()?.let { return it } }
        }
        return null
    }

    /** Último recurso para el total: el mayor importe del documento. */
    private fun mayorImporte(filas: List<String>): BigDecimal? = filas.flatMap { importesDe(it) }.maxOrNull()

    /** Calcula el importe que falta a partir de los otros dos: total = base + IVA. */
    private fun completarImportes(base: BigDecimal?, iva: BigDecimal?, total: BigDecimal?): Triple<BigDecimal?, BigDecimal?, BigDecimal?> {
        var b = base; var i = iva; var t = total
        if (t == null && b != null && i != null) t = b + i
        if (i == null && b != null && t != null && t >= b) i = t - b
        if (b == null && t != null && i != null && t >= i) b = t - i
        return Triple(b, i, t)
    }

    // ---------------------------------------------------------------- utilidades

    /** Quita tildes conservando la longitud del texto: "Albarán Nº" -> "Albaran Nº". */
    private fun sinTildes(texto: String): String =
        Normalizer.normalize(texto, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
}
