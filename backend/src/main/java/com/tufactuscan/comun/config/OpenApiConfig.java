package com.tufactuscan.comun.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuración de la documentación de la API (OpenAPI 3 + Swagger UI).
 *
 * <p>Uso: con el backend arrancado, abrir {@code http://localhost:8080/swagger-ui.html}.
 * Para probar las rutas protegidas:</p>
 * <ol>
 *   <li>Ejecutar {@code POST /api/auth/login} y copiar el {@code token}.</li>
 *   <li>Pulsar «Authorize», pegar el token (sin la palabra Bearer) y aceptar.</li>
 * </ol>
 *
 * <p>springdoc genera la documentación leyendo los controladores; aquí solo
 * se añaden los datos generales y el esquema de seguridad JWT.</p>
 */
@Configuration
public class OpenApiConfig {

    private static final String ESQUEMA_JWT = "jwt";

    @Bean
    public OpenAPI documentacionApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("TuFactuScan API")
                        .version("1.0")
                        .description("""
                                API REST de TuFactuScan: digitalización de facturas y albaranes para pequeñas empresas.
                                Servidor en Java 21 con Spring Boot. Todas las rutas, salvo el registro, el login y
                                el estado, necesitan un token JWT (botón «Authorize»).""")
                        .contact(new Contact().name("Ildemaro Gotera · Proyecto Final DAM")))
                .components(new Components().addSecuritySchemes(ESQUEMA_JWT, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Token obtenido en POST /api/auth/login")))
                .addSecurityItem(new SecurityRequirement().addList(ESQUEMA_JWT));
    }
}
