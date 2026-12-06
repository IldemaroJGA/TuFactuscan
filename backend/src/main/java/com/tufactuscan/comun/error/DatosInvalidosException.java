package com.tufactuscan.comun.error;

/**
 * Error 400 de una regla de negocio sobre un campo concreto.
 *
 * <p>Uso: {@code throw new DatosInvalidosException("nif", "El NIF no es válido");}</p>
 *
 * <p>Se responde con el mismo formato que las validaciones automáticas
 * (@NotBlank, @Email...), con el campo y su mensaje en "campos", para que
 * la app pueda marcar en rojo el campo exacto.</p>
 */
public class DatosInvalidosException extends RuntimeException {

    private final String campo;

    public DatosInvalidosException(String campo, String mensaje) {
        super(mensaje);
        this.campo = campo;
    }

    /** Nombre del campo del JSON que tiene el error (por ejemplo "nif"). */
    public String getCampo() {
        return campo;
    }
}
