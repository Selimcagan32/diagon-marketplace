package com.selimcagan.diagon.common.logging;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.tracing.Tracer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.logging.logback.StructuredLogEncoder;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Bir iz (trace) içinde yazılan log satırı iz kimliğini taşımalı: Micrometer Tracing, açık span'in
 * kimliklerini MDC'ye koyar, Kafka'ya giden JSON satırına da "traceId" ve "spanId" alanları olarak geçer.
 * Böylece Grafana'da bir izden o isteğin loglarına gidilebilir.
 *
 * Testlerde izler dışarı gönderilmez ama tracer çalışır; kimlikler gerçektir.
 */
@SpringBootTest
class TraceIdInLogsTest {

    @Autowired
    private ObservationRegistry observationRegistry;

    @Autowired
    private Tracer tracer;

    @Autowired
    private JsonMapper jsonMapper;

    private final Logger logger = (Logger) LoggerFactory.getLogger(TraceIdInLogsTest.class);
    private final ListAppender<ILoggingEvent> captured = new ListAppender<>();

    @BeforeEach
    void captureLogs() {
        captured.start();
        logger.addAppender(captured);
    }

    @AfterEach
    void stopCapturing() {
        logger.detachAppender(captured);
    }

    @Test
    void logInsideTraceCarriesTraceIdAndOutsideDoesNot() {
        String[] ids = new String[2];
        Observation.createNotStarted("iz.testi", observationRegistry).observe(() -> {
            ids[0] = tracer.currentSpan().context().traceId();
            ids[1] = tracer.currentSpan().context().spanId();
            logger.info("iz içindeki log");
        });
        logger.info("iz dışındaki log");

        assertThat(ids[0]).matches("[0-9a-f]{32}");
        assertThat(ids[1]).matches("[0-9a-f]{16}");
        assertThat(captured.list).hasSize(2);
        assertThat(captured.list.get(0).getMDCPropertyMap())
                .containsEntry("traceId", ids[0])
                .containsEntry("spanId", ids[1]);
        assertThat(captured.list.get(1).getMDCPropertyMap()).doesNotContainKey("traceId");

        // Kafka'ya giden biçim (logback-spring.xml'deki encoder ile aynı): iz kimliği JSON'da ayrı alan.
        JsonNode json = jsonMapper.readTree(ecsJson(captured.list.get(0)));
        assertThat(json.get("traceId").asString()).isEqualTo(ids[0]);
        assertThat(json.get("spanId").asString()).isEqualTo(ids[1]);
    }

    private static String ecsJson(ILoggingEvent event) {
        StructuredLogEncoder encoder = new StructuredLogEncoder();
        encoder.setContext((LoggerContext) LoggerFactory.getILoggerFactory());
        encoder.setFormat("ecs");
        encoder.start();
        try {
            return new String(encoder.encode(event), StandardCharsets.UTF_8);
        } finally {
            encoder.stop();
        }
    }
}
