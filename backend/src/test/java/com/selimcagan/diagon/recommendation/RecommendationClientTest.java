package com.selimcagan.diagon.recommendation;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Gerçek bir HTTP sunucusuna (JDK'nın küçük sunucusu) istek atar; ml-service'in cevapları burada taklit edilir.
 * Devre kesici uygulamadaki ayarlarla kurulur.
 */
class RecommendationClientTest {

    private HttpServer server;
    private String baseUrl;
    private final List<String> receivedPaths = new CopyOnWriteArrayList<>();
    private volatile int status = 200;
    private volatile String body = "{\"productId\":\"x\",\"recommendations\":[]}";
    private volatile long delayMillis = 0;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/recommendations", this::handle);
        server.start();
        baseUrl = "http://localhost:" + server.getAddress().getPort();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void returnsProductIdsInServiceOrder() {
        UUID product = UUID.randomUUID();
        UUID often = UUID.randomUUID();
        UUID rarely = UUID.randomUUID();
        body = """
                {"productId":"%s","recommendations":[{"productId":"%s","score":5},{"productId":"%s","score":1}]}
                """.formatted(product, often, rarely);

        List<UUID> result = client(RecommendationClient.defaultCircuitBreaker()).recommend(product, 4);

        assertThat(result).containsExactly(often, rarely);
        assertThat(receivedPaths).containsExactly("/recommendations/" + product + "?limit=4");
    }

    @Test
    void serverErrorReturnsEmptyList() {
        status = 503;

        assertThat(client(RecommendationClient.defaultCircuitBreaker()).recommend(UUID.randomUUID(), 4)).isEmpty();
    }

    @Test
    void timeoutReturnsEmptyList() {
        delayMillis = 1_000;

        assertThat(client(RecommendationClient.defaultCircuitBreaker()).recommend(UUID.randomUUID(), 4)).isEmpty();
    }

    @Test
    void serviceDownReturnsEmptyList() {
        server.stop(0);

        assertThat(client(RecommendationClient.defaultCircuitBreaker()).recommend(UUID.randomUUID(), 4)).isEmpty();
    }

    @Test
    void circuitOpensAfterRepeatedFailuresAndStopsCallingService() {
        status = 503;
        CircuitBreaker circuitBreaker = RecommendationClient.defaultCircuitBreaker();
        RecommendationClient client = client(circuitBreaker);

        // 5 çağrının hepsi hata: en az 5 çağrı, yüzde 100 hata, devre açılır.
        for (int i = 0; i < 5; i++) {
            assertThat(client.recommend(UUID.randomUUID(), 4)).isEmpty();
        }
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        // Devre açıkken ml-service iyileşse de istek gitmez; sayfa hemen boş öneriyle açılır.
        status = 200;
        assertThat(client.recommend(UUID.randomUUID(), 4)).isEmpty();
        assertThat(receivedPaths).hasSize(5);
    }

    private RecommendationClient client(CircuitBreaker circuitBreaker) {
        RecommendationProperties properties = new RecommendationProperties(baseUrl, Duration.ofMillis(500),
                Duration.ofMillis(300));
        return new RecommendationClient(properties, ObservationRegistry.NOOP, circuitBreaker);
    }

    private void handle(HttpExchange exchange) throws IOException {
        receivedPaths.add(exchange.getRequestURI().toString());
        try {
            Thread.sleep(delayMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        } catch (IOException ignored) {
            // İstemci zaman aşımında bağlantıyı kapatmış olabilir.
        }
    }
}
