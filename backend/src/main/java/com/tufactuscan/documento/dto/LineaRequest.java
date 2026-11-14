package com.tufactuscan.documento.dto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

/**
 * Una línea de detalle dentro de {@link DocumentoRequest}.
 *
 * <p>Uso: opcional. Si el OCR detecta conceptos, la app los envía aquí.</p>
 */
public record LineaRequest(

        @NotBlank(message = "La descripción es obligatoria")
        @Size(max = 255)
        String descripcion,

        @NotNull(message = "La cantidad es obligatoria")
        @Positive(message = "La cantidad debe ser mayor que 0")
        @Digits(integer = 7, fraction = 3)
        BigDecimal cantidad,

        @PositiveOrZero
        @Digits(integer = 8, fraction = 4)
        BigDecimal precioUnitario,

        @DecimalMin(value = "0.00", message = "El IVA no puede ser negativo")
        @DecimalMax(value = "100.00", message = "El IVA no puede superar el 100 %")
        BigDecimal ivaPorcentaje,

        @PositiveOrZero
        @Digits(integer = 10, fraction = 2)
        BigDecimal importe) {
}
