package com.selimcagan.diagon.payment;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gerçek bir HTTP sunucusuna (JDK'nın küçük sunucusu) istek atar; sağlayıcının cevapları burada taklit edilir.
 */
class HttpPaymentProviderTest {

    private HttpServer server;
    private HttpPaymentProvider provider;

    private final AtomicReference<String> receivedKey = new AtomicReference<>();
    private final AtomicReference<String> receivedBody = new AtomicReference<>();

    private volatile int responseStatus;
    private volatile String responseBody;
    private volatile long responseDelayMillis;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/api/v1/charges", this::handle);
        server.start();
        provider = new HttpPaymentProvider(new PaymentProperties(
                "http://localhost:" + server.getAddress().getPort(), Duration.ofSeconds(1), Duration.ofMillis(300)));
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void approvedChargeSendsPaymentIdAsIdempotencyKey() {
        respond(200, """
                {"paymentId":"sim-1","status":"APPROVED","declineReason":null,"amount":150.00}
                """);
        UUID paymentId = UUID.randomUUID();

        ChargeResult result = provider.charge(command(paymentId));

        assertThat(result).isEqualTo(ChargeResult.approved("sim-1"));
        assertThat(receivedKey.get()).isEqualTo(paymentId.toString());
        assertThat(receivedBody.get())
                .contains("\"cardNumber\":\"4242424242424242\"")
                .contains("\"currency\":\"TRY\"")
                .contains("\"reference\":\"ORD-1\"");
    }

    @Test
    void declinedChargeReturnsReason() {
        respond(200, """
                {"paymentId":"sim-2","status":"DECLINED","declineReason":"CARD_DECLINED"}
                """);

        ChargeResult result = provider.charge(command(UUID.randomUUID()));

        assertThat(result).isEqualTo(ChargeResult.declined("sim-2", "CARD_DECLINED"));
    }

    @Test
    void serverErrorIsProviderException() {
        respond(503, "{}");

        assertThatThrownBy(() -> provider.charge(command(UUID.randomUUID())))
                .isInstanceOf(PaymentProviderException.class);
    }

    @Test
    void slowResponseTimesOut() {
        respond(200, """
                {"paymentId":"sim-3","status":"APPROVED"}
                """);
        responseDelayMillis = 1_000;

        assertThatThrownBy(() -> provider.charge(command(UUID.randomUUID())))
                .isInstanceOf(PaymentProviderException.class);
    }

    @Test
    void unreachableProviderIsProviderException() {
        server.stop(0);

        assertThatThrownBy(() -> provider.charge(command(UUID.randomUUID())))
                .isInstanceOf(PaymentProviderException.class);
    }

    private void respond(int status, String body) {
        this.responseStatus = status;
        this.responseBody = body;
    }

    private void handle(HttpExchange exchange) throws IOException {
        receivedKey.set(exchange.getRequestHeaders().getFirst(HttpPaymentProvider.IDEMPOTENCY_KEY_HEADER));
        receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        try {
            Thread.sleep(responseDelayMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        byte[] bytes = responseBody.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        try (OutputStream out = exchange.getResponseBody()) {
            exchange.sendResponseHeaders(responseStatus, bytes.length);
            out.write(bytes);
        } catch (IOException ignored) {
            // İstemci zaman aşımında bağlantıyı kapatmış olabilir.
        }
    }

    private static ChargeCommand command(UUID paymentId) {
        return new ChargeCommand(paymentId, "ORD-1", new java.math.BigDecimal("150.00"), "TRY", "4242424242424242");
    }
}
