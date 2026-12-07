package com.tufactuscan.empresa;

import com.tufactuscan.comun.validacion.ValidadorNif;
import com.tufactuscan.usuario.Cargo;

import java.util.EnumSet;
import java.util.Set;

import static com.tufactuscan.usuario.Cargo.*;

/**
 * Tipo de empresa (forma jurídica) del cliente de TuFactuScan.
 *
 * <p>Uso: se elige en el registro y decide dos reglas de negocio:</p>
 * <ul>
 *   <li>Qué identificador es válido ({@link #identificadorValido(String)}):
 *       un autónomo usa su DNI o NIE; una S.L. un CIF que empieza por B y una
 *       S.A. un CIF que empieza por A.</li>
 *   <li>Qué cargos puede tener el responsable ({@link #admite(Cargo)}).</li>
 * </ul>
 * <p>TuFactuScan se dirige a autónomos y pymes con forma de S.L. o S.A.; otras
 * formas jurídicas (C.B., S.C., cooperativas) quedan para vías futuras.</p>
 */
public enum FormaJuridica {

    AUTONOMO("Autónomo/a", null,
            EnumSet.of(TITULAR, APODERADO_REPRESENTANTE, GESTORIA_EXTERNA)),
    SL("Sociedad Limitada (S.L. / S.L.U.)", 'B',
            EnumSet.of(ADMINISTRADOR_UNICO, SOCIO, SOCIO_UNICO, APODERADO, GESTORIA_EXTERNA)),
    SA("Sociedad Anónima (S.A.)", 'A',
            EnumSet.of(ADMINISTRADOR, PRESIDENTE, GERENTE, APODERADO, GESTORIA_EXTERNA));

    private final String etiqueta;
    /** Primera letra del CIF; null si el identificador es un DNI o NIE (persona física). */
    private final Character letraCif;
    private final Set<Cargo> cargos;

    FormaJuridica(String etiqueta, Character letraCif, Set<Cargo> cargos) {
        this.etiqueta = etiqueta;
        this.letraCif = letraCif;
        this.cargos = cargos;
    }

    public String getEtiqueta() {
        return etiqueta;
    }

    /** Indica si el cargo es propio de este tipo de empresa (p. ej. no hay «Socio/a» en un autónomo). */
    public boolean admite(Cargo cargo) {
        return cargo != null && cargos.contains(cargo);
    }

    /**
     * Comprueba que el identificador (ya normalizado) es válido y es el que
     * corresponde a este tipo de empresa.
     */
    public boolean identificadorValido(String nif) {
        if (nif == null || !ValidadorNif.esValido(nif)) {
            return false;
        }
        return (letraCif == null)
                ? ValidadorNif.esPersonaFisica(nif)
                : nif.charAt(0) == letraCif;
    }
}
