package com.tufactuscan.comun.validacion;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Comprueba NIF españoles: DNI, NIE y CIF, incluida su letra o dígito de control.
 *
 * <p>Uso:</p>
 * <pre>
 *   String nif = ValidadorNif.normalizar(" b-12.345.674 ");   // "B12345674"
 *   boolean ok = ValidadorNif.esValido(nif);                  // true
 * </pre>
 *
 * <p>Lo usan el registro de empresas y el alta de proveedores. La app
 * Android aplica el mismo algoritmo (ExtractorDatos.esNifValido) para
 * avisar antes de enviar, pero quien decide es siempre el servidor.</p>
 */
public final class ValidadorNif {

    private static final String LETRAS_DNI = "TRWAGMYFPDXBNJZSQVHLCKE";
    private static final String LETRAS_CIF = "JABCDEFGHI";

    private static final Pattern DNI = Pattern.compile("\\d{8}[A-Z]");
    private static final Pattern NIE = Pattern.compile("[XYZ]\\d{7}[A-Z]");
    private static final Pattern CIF = Pattern.compile("[A-HJNPQRSUVW]\\d{7}[0-9A-J]");

    private ValidadorNif() {
        // Clase de utilidades: no se instancia
    }

    /** Quita espacios, guiones y puntos y pasa a mayúsculas. Devuelve null si está vacío. */
    public static String normalizar(String nif) {
        if (nif == null || nif.isBlank()) {
            return null;
        }
        return nif.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    /** Indica si el NIF (ya normalizado) tiene formato y control correctos. */
    public static boolean esValido(String nif) {
        if (nif == null) {
            return false;
        }
        if (DNI.matcher(nif).matches()) {
            return LETRAS_DNI.charAt(Integer.parseInt(nif.substring(0, 8)) % 23) == nif.charAt(8);
        }
        if (NIE.matcher(nif).matches()) {
            int numero = Integer.parseInt("XYZ".indexOf(nif.charAt(0)) + nif.substring(1, 8));
            return LETRAS_DNI.charAt(numero % 23) == nif.charAt(8);
        }
        if (CIF.matcher(nif).matches()) {
            // Suma de las cifras en posición par + suma de las cifras de (cifra impar x 2)
            int suma = 0;
            for (int i = 1; i <= 7; i++) {
                int d = nif.charAt(i) - '0';
                suma += (i % 2 == 0) ? d : (d * 2) / 10 + (d * 2) % 10;
            }
            int control = (10 - suma % 10) % 10;
            char c = nif.charAt(8);
            return c == (char) ('0' + control) || c == LETRAS_CIF.charAt(control);
        }
        return false;
    }

    /** Indica si es el NIF de una persona física (DNI o NIE): un autónomo. Si no, es una sociedad (CIF). */
    public static boolean esPersonaFisica(String nif) {
        return nif != null && (DNI.matcher(nif).matches() || NIE.matcher(nif).matches());
    }
}
