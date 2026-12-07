package com.tufactuscan.app.ui.registro

import com.tufactuscan.app.ocr.ExtractorDatos

/** Cargo del responsable: código que entiende el servidor y texto que se muestra. */
data class CargoOpcion(val codigo: String, val etiqueta: String)

/**
 * Tipos de empresa del registro, sus cargos y su regla del identificador.
 *
 * Uso: la pantalla de registro muestra un botón de opción por tipo; al elegir
 * uno cambian la etiqueta del identificador, la de la razón social y la lista
 * de cargos. Son las mismas reglas que FormaJuridica.java en el backend:
 * - Autónomo/a: DNI o NIE (persona física).
 * - S.L.: CIF que empieza por B.  - S.A.: CIF que empieza por A.
 */
enum class FormaJuridicaOpcion(
    val codigo: String,
    val etiqueta: String,
    val ayuda: String,
    val etiquetaIdentificador: String,
    val ejemploIdentificador: String,
    val etiquetaRazonSocial: String,
    private val letraCif: Char?,
    val cargos: List<CargoOpcion>
) {
    AUTONOMO(
        "AUTONOMO", "Autónomo/a", "Trabajo por cuenta propia con mi DNI o NIE",
        "DNI o NIE", "12345678Z", "Nombre y apellidos (titular)", null,
        listOf(
            CargoOpcion("TITULAR", "Titular"),
            CargoOpcion("APODERADO_REPRESENTANTE", "Apoderado/a o representante"),
            CargoOpcion("GESTORIA_EXTERNA", "Gestoría o asesoría externa")
        )
    ),
    SL(
        "SL", "Sociedad Limitada (S.L. / S.L.U.)", "El CIF empieza por B",
        "CIF", "B12345674", "Razón social", 'B',
        listOf(
            CargoOpcion("ADMINISTRADOR_UNICO", "Administrador/a único/a"),
            CargoOpcion("SOCIO", "Socio/a"),
            CargoOpcion("SOCIO_UNICO", "Socio/a único/a (S.L.U.)"),
            CargoOpcion("APODERADO", "Apoderado/a"),
            CargoOpcion("GESTORIA_EXTERNA", "Gestoría o asesoría externa")
        )
    ),
    SA(
        "SA", "Sociedad Anónima (S.A.)", "El CIF empieza por A",
        "CIF", "A11111119", "Razón social", 'A',
        listOf(
            CargoOpcion("ADMINISTRADOR", "Administrador/a"),
            CargoOpcion("PRESIDENTE", "Presidente/a"),
            CargoOpcion("GERENTE", "Gerente o director/a general"),
            CargoOpcion("APODERADO", "Apoderado/a"),
            CargoOpcion("GESTORIA_EXTERNA", "Gestoría o asesoría externa")
        )
    );

    /**
     * El identificador (ya normalizado: "B12345674") es válido y es el que
     * corresponde a este tipo: letra o dígito de control correcto y, además,
     * DNI/NIE para un autónomo o CIF con la letra de la sociedad.
     */
    fun identificadorValido(nif: String): Boolean {
        if (!ExtractorDatos.esNifValido(nif)) return false
        return if (letraCif == null) PERSONA_FISICA.matches(nif) else nif.first() == letraCif
    }

    private companion object {
        /** DNI (8 cifras y letra) o NIE (X/Y/Z, 7 cifras y letra). */
        val PERSONA_FISICA = Regex("\\d{8}[A-Z]|[XYZ]\\d{7}[A-Z]")
    }
}
