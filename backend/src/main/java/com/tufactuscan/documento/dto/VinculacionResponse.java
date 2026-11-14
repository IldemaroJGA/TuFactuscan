package com.tufactuscan.documento.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Resultado de vincular o desvincular albaranes de una factura.
 *
 * <p>Uso: la app y el panel muestran si la suma de los albaranes coincide con
 * el total de la factura ({@code cuadra}) y la diferencia si no coincide.</p>
 *
 * @param diferencia totalFactura - sumaAlbaranes (0 si cuadra)
 */
public record VinculacionResponse(Long facturaId, BigDecimal totalFactura, BigDecimal sumaAlbaranes,
                                  BigDecimal diferencia, boolean cuadra, List<DocumentoResumen> albaranes) {
}
