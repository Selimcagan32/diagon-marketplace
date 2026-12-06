package com.selimcagan.diagon.identity;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.selimcagan.diagon.common.exception.NotFoundException;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * UserRoleApi'nin Keycloak ile çalışan hali.
 * Önce servis hesabıyla token alır, sonra yönetim API'si üzerinden rolü atar.
 */
@Component
@EnableConfigurationProperties(KeycloakAdminProperties.class)
public class KeycloakUserRoleClient implements UserRoleApi {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    private final KeycloakAdminProperties properties;
    private final RestClient restClient;

    public KeycloakUserRoleClient(KeycloakAdminProperties properties) {
        this.properties = properties;

        // Keycloak cevap vermezse istek 5 saniyede kesilir, backend sonsuza kadar beklemez.
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(TIMEOUT);

        this.restClient = RestClient.builder()
                .baseUrl(properties.serverUrl())
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public void assignRealmRole(UUID userId, String roleName) {
        String token = fetchServiceAccountToken();

        // 1. Rolün Keycloak'taki tam kaydını al (atama için id ve ad birlikte gerekiyor).
        RoleRepresentation role = restClient.get()
                .uri("/admin/realms/{realm}/roles/{role}", properties.realm(), roleName)
                .headers(headers -> headers.setBearerAuth(token))
                .retrieve()
                .body(RoleRepresentation.class);

        if (role == null) {
            throw new IllegalStateException("Keycloak'ta rol bulunamadı: " + roleName);
        }

        // 2. Rolü kullanıcıya ata. Kullanıcı yoksa Keycloak 404 döner.
        restClient.post()
                .uri("/admin/realms/{realm}/users/{userId}/role-mappings/realm", properties.realm(), userId)
                .headers(headers -> headers.setBearerAuth(token))
                .contentType(MediaType.APPLICATION_JSON)
                .body(List.of(role))
                .retrieve()
                .onStatus(status -> status.isSameCodeAs(HttpStatus.NOT_FOUND), (request, response) -> {
                    throw new NotFoundException("Kullanıcı bulunamadı");
                })
                .toBodilessEntity();
    }

    /** Client credentials: kullanıcı yok, backend client id ve secret ile kendi adına token alır. */
    private String fetchServiceAccountToken() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "client_credentials");
        form.add("client_id", properties.clientId());
        form.add("client_secret", properties.clientSecret());

        TokenResponse response = restClient.post()
                .uri("/realms/{realm}/protocol/openid-connect/token", properties.realm())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(TokenResponse.class);

        if (response == null || response.accessToken() == null) {
            throw new IllegalStateException("Keycloak servis hesabı token'ı alınamadı");
        }
        return response.accessToken();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TokenResponse(@JsonProperty("access_token") String accessToken) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RoleRepresentation(String id, String name) {
    }
}