package com.tufactuscan.comun.limite;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Límites de peticiones por minuto, leídos de {@code application.yml}
 * (sección {@code tufactuscan.limite}).
 *
 * <p>Uso: {@link FiltroLimitePeticiones} los consulta en cada petición. Se
 * pueden cambiar con variables de entorno sin tocar el código.</p>
 *
 * @param activo             activa o desactiva el límite por completo
 * @param confiarProxy       si es {@code true}, la IP del cliente se toma de la
 *                           cabecera {@code X-Forwarded-For} (solo detrás de un
 *                           proxy de confianza como ngrok; si no, se podría falsificar)
 * @param publicasPorMinuto  login y registro, contados por dirección IP
 * @param subidasPorMinuto   sincronización y subida de ficheros, contadas por usuario
 * @param generalPorMinuto   resto de la API, contado por usuario
 */
@ConfigurationProperties(prefix = "tufactuscan.limite")
public record LimitePeticionesProperties(
        boolean activo,
        boolean confiarProxy,
        int publicasPorMinuto,
        int subidasPorMinuto,
        int generalPorMinuto) {
}
