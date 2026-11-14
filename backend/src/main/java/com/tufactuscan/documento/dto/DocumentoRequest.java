package com.tufactuscan.documento.dto;

import com.tufactuscan.documento.TipoDocumento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Datos para crear o editar un documento.
 *
 * <p>Uso: cuerpo JSON de {@code POST /api/documentos} (crear) y
 * {@code PUT /api/documentos/{id}} (editar). El {@code uuid} lo genera la
 * app al escanear; al editar se ignora porque no puede cambiar.</p>
 *
 * <p>Los importes se validan como no negativos y con 2 decimales.</p>
 */
public record DocumentoRequest(

        @NotBlank(message = "El uuid es obligatorio")
        @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
                message = "El uuid no tiene un formato válido")
        String uuid,

        @NotNull(message = "El tipo es obligatorio (FACTURA o ALBARAN)")
        TipoDocumento tipo,

        Long proveedorId,

        @Size(max = 50)
        String numero,

        @PastOrPresent(message = "La fecha no puede ser futura")
        LocalDate fechaEmision,

        @PositiveOrZero(message = "La base imponible no puede ser negativa")
        @Digits(integer = 10, fraction = 2)
        BigDecimal baseImponible,

        @PositiveOrZero(message = "La cuota de IVA no puede ser negativa")
        @Digits(integer = 10, fraction = 2)
        BigDecimal cuotaIva,

        @PositiveOrZero(message = "El total no puede ser negativo")
        @Digits(integer = 10, fraction = 2)
        BigDecimal total,

        @Size(max = 20000)
        String textoOcr,

        @Size(max = 500)
        String observaciones,

        @Valid
        List<LineaRequest> lineas) {
}
