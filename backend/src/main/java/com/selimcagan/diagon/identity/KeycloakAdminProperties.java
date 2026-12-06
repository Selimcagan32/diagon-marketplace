package com.selimcagan.diagon.identity;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Backend'in Keycloak yönetim API'sine bağlanma bilgileri.
 * Değerler application.yaml'daki "diagon.keycloak-admin" bölümünden gelir.
 */
@ConfigurationProperties(prefix = "diagon.keycloak-admin")
public record KeycloakAdminProperties(String serverUrl, String realm, String clientId, String clientSecret) {
}
