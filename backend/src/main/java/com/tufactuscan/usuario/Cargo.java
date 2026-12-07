package com.tufactuscan.usuario;

/**
 * Cargo de la persona que registra la empresa (el responsable).
 *
 * <p>Uso: se elige en el registro de clientes. Es un dato informativo: los
 * permisos dentro de la app los da {@link Rol} (ADMIN o EMPLEADO). Qué
 * cargos son posibles depende del tipo de empresa
 * ({@link com.tufactuscan.empresa.FormaJuridica#admite(Cargo)}).</p>
 *
 * <p>Se guarda por su nombre (columna {@code usuario.cargo}).</p>
 */
public enum Cargo {

    TITULAR("Titular"),
    APODERADO_REPRESENTANTE("Apoderado/a o representante"),
    ADMINISTRADOR_UNICO("Administrador/a único/a"),
    SOCIO("Socio/a"),
    SOCIO_UNICO("Socio/a único/a (S.L.U.)"),
    APODERADO("Apoderado/a"),
    ADMINISTRADOR("Administrador/a"),
    PRESIDENTE("Presidente/a"),
    GERENTE("Gerente o director/a general"),
    GESTORIA_EXTERNA("Gestoría o asesoría externa");

    private final String etiqueta;

    Cargo(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    /** Texto que se muestra al usuario. */
    public String getEtiqueta() {
        return etiqueta;
    }
}
