package com.selimcagan.diagon.common;

import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.sdk.resources.Resource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Kubernetes'in kullandığı adresler: liveness ve readiness giriş istemeden cevap verir.
 * Her kopya metriklerde kendi kimliğiyle görünür.
 */
@SpringBootTest
@AutoConfigureMockMvc
class HealthProbesTest {

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private Resource resource;

    @Test
    void livenessIsPublicAndUp() {
        assertThat(mvc.get().uri("/actuator/health/liveness"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.status").isEqualTo("UP");
    }

    @Test
    void readinessIsPublicAndUp() {
        assertThat(mvc.get().uri("/actuator/health/readiness"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.status").isEqualTo("UP");
    }

    @Test
    void metricsCarryInstanceId() {
        assertThat(resource.getAttribute(AttributeKey.stringKey("service.instance.id"))).isNotBlank();
    }
}
