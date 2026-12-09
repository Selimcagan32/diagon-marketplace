package com.selimcagan.diagon.common.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Swagger UI ayarları. Korumalı adresleri denemek için sağ üstteki "Authorize"
 * düğmesine Keycloak'tan alınan access token yapıştırılır; açık adresler token'sız çalışır.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "Diagon API", version = "v1",
                description = "Çok satıcılı e-ticaret pazar yeri"),
        security = @SecurityRequirement(name = "bearerAuth"))
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {
}
