package com.selimcagan.diagon.payment;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.micrometer.observation.ObservationRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gerçek bir HTTP sunucusuna (JDK'nın küçük sunucusu) istek atar; sağlayıcının cevapları burada taklit edilir.
 * Retry ve devre kesici uygulamadaki ayarlarla (PaymentResilienceConfig) kurulur; sadece devrenin yeniden
 * kapanmasını deneyen test kısa bekleme süreli kendi devre kesicisini kullanır.
 */
class HttpPaymentProviderTest {

    private static final String APPROVED = """
            {"paymentId":"sim-1","status":"APPROVED","declineReason":null,"amount":150.00}
            """;

    private final PaymentResilienceConfig resilienceConfig = new PaymentResilienceConfig();

    private HttpServer server;
    private String baseUrl;

    /** Sıradaki cevaplar; boşalınca son ayarlanan cevap tekrar edilir. */
    private final ConcurrentLinkedQueue<Reply> replies = new ConcurrentLinkedQueue<>();
    private volatile Reply defaultReply = new Reply(200, APPROVED, 0);
    private final List<String> receivedKeys = new CopyOnWriteArrayList<>();
    private volatile String receivedBody;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool());
        server.createContext("/api/v1/charges", this::handle);
        server.start();
        baseUrl = "http://localhost:" + server.getAddress().getPort();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void approvedChargeSendsPaymentIdAsIdempotencyKey() {
        HttpPaymentProvider provider = provider(resilienceConfig.paymentProviderCircuitBreaker());
        UUID paymentId = UUID.randomUUID();

        ChargeResult result = provider.charge(command(paymentId));

        assertThat(result).isEqualTo(ChargeResult.approved("sim-1"));
        assertThat(receivedKeys).containsExactly(paymentId.toString());
        assertThat(receivedBody)
                .contains("\"cardNumber\":\"4242424242424242\"")
                .contains("\"currency\":\"TRY\"")
                .contains("\"reference\":\"ORD-1\"");
    }

    @Test
    void declinedChargeReturnsReasonWithoutRetry() {
        defaultReply = new Reply(200, """
                {"paymentId":"sim-2","status":"DECLINED","declineReason":"CARD_DECLINED"}
                """, 0);

        ChargeResult result = provider(resilienceConfig.paymentProviderCircuitBreaker())
                .charge(command(UUID.randomUUID()));

        assertThat(result).isEqualTo(ChargeResult.declined("sim-2", "CARD_DECLINED"));
        assertThat(receivedKeys).hasSize(1);
    }

    @Test
    void transientErrorsAreRetriedWithSameIdempotencyKey() {
        replies.add(new Reply(503, "{}", 0));
        replies.add(new Reply(503, "{}", 0));
        UUID paymentId = UUID.randomUUID();

        ChargeResult result = provider(resilienceConfig.paymentProviderCircuitBreaker()).charge(command(paymentId));

        // İki hata, üçüncü denemede onay. Üç istek de aynı anahtarla gitti: sağlayıcı tek ödeme görür.
        assertThat(result.approved()).isTrue();
        assertThat(receivedKeys).hasSize(3).containsOnly(paymentId.toString());
    }

    @Test
    void timeoutIsRetriedThenGivesUp() {
        defaultReply = new Reply(200, APPROVED, 1_000);

        assertThatThrownBy(() -> provider(resilienceConfig.paymentProviderCircuitBreaker())
                .charge(command(UUID.randomUUID())))
                // Sağlayıcı isteği almış olabilir: "gönderilmedi" denemez.
                .isInstanceOf(PaymentProviderException.class)
                .isNotInstanceOf(PaymentNotSentException.class)
                .extracting("retryable").isEqualTo(true);
        assertThat(receivedKeys).hasSize(3);
    }

    @Test
    void clientErrorIsNotRetried() {
        defaultReply = new Reply(400, "{}", 0);

        assertThatThrownBy(() -> provider(resilienceConfig.paymentProviderCircuitBreaker())
                .charge(command(UUID.randomUUID())))
                .isInstanceOf(PaymentProviderException.class)
                .extracting("retryable").isEqualTo(false);
        assertThat(receivedKeys).hasSize(1);
    }

    @Test
    void circuitOpensAfterRepeatedFailuresAndStopsCallingProvider() {
        defaultReply = new Reply(503, "{}", 0);
        CircuitBreaker circuitBreaker = resilienceConfig.paymentProviderCircuitBreaker();
        HttpPaymentProvider provider = provider(circuitBreaker);

        // Her ödeme 3 deneme yapar; iki ödemede 6 hata birikir, devre açılır.
        for (int i = 0; i < 2; i++) {
            assertThatThrownBy(() -> provider.charge(command(UUID.randomUUID())))
                    .isInstanceOf(PaymentProviderException.class);
        }
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);
        int sentBefore = receivedKeys.size();

        // Devre açıkken istek hiç gönderilmez, tekrar da denenmez; cevap hemen gelir.
        assertThatThrownBy(() -> provider.charge(command(UUID.randomUUID())))
                .isInstanceOf(PaymentProviderException.class)
                .isInstanceOf(PaymentNotSentException.class)
                .hasMessageContaining("devre açık");
        assertThat(receivedKeys).hasSize(sentBefore);
    }

    @Test
    void circuitClosesAgainWhenProviderRecovers() throws InterruptedException {
        CircuitBreaker circuitBreaker = CircuitBreaker.of("test", CircuitBreakerConfig.custom()
                .slidingWindowSize(2)
                .minimumNumberOfCalls(2)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofMillis(200))
                .permittedNumberOfCallsInHalfOpenState(1)
                .recordException(PaymentProviderException::isTransient)
                .build());
        HttpPaymentProvider provider =
                new HttpPaymentProvider(properties(), noRetry(), circuitBreaker, ObservationRegistry.NOOP);

        defaultReply = new Reply(503, "{}", 0);
        for (int i = 0; i < 2; i++) {
            assertThatThrownBy(() -> provider.charge(command(UUID.randomUUID())))
                    .isInstanceOf(PaymentProviderException.class);
        }
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.OPEN);

        // Bekleme süresi dolar, sağlayıcı düzelir: deneme çağrısı geçer ve devre kapanır.
        Thread.sleep(300);
        defaultReply = new Reply(200, APPROVED, 0);

        assertThat(provider.charge(command(UUID.randomUUID())).approved()).isTrue();
        assertThat(circuitBreaker.getState()).isEqualTo(CircuitBreaker.State.CLOSED);
    }

    @Test
    void unreachableProviderMeansNotSent() {
        server.stop(0);

        assertThatThrownBy(() -> provider(resilienceConfig.paymentProviderCircuitBreaker())
                .charge(command(UUID.randomUUID())))
                .isInstanceOf(PaymentNotSentException.class)
                .extracting("retryable").isEqualTo(true);
    }

    @Test
    void circuitOpeningAfterTimeoutIsStillUncertain() {
        // İlk deneme zaman aşımına uğrar ve devreyi açar; ikinci deneme hiç gönderilmez.
        CircuitBreaker circuitBreaker = CircuitBreaker.of("test", CircuitBreakerConfig.custom()
                .slidingWindowSize(1)
                .minimumNumberOfCalls(1)
                .recordException(PaymentProviderException::isTransient)
                .build());
        defaultReply = new Reply(200, APPROVED, 1_000);

        assertThatThrownBy(() -> provider(circuitBreaker).charge(command(UUID.randomUUID())))
                .isInstanceOf(PaymentProviderException.class)
                .isNotInstanceOf(PaymentNotSentException.class)
                .hasMessageContaining("devre açık");
        assertThat(receivedKeys).hasSize(1);
    }

    @Test
    void findChargeReturnsResultOrEmpty() {
        HttpPaymentProvider provider = provider(resilienceConfig.paymentProviderCircuitBreaker());

        assertThat(provider.findCharge(UUID.randomUUID())).contains(ChargeResult.approved("sim-1"));

        defaultReply = new Reply(404, "{}", 0);
        assertThat(provider.findCharge(UUID.randomUUID())).isEmpty();
    }

    @Test
    void findChargeHasNoAnswerWhileProcessingOrOnServerError() {
        HttpPaymentProvider provider = provider(resilienceConfig.paymentProviderCircuitBreaker());

        defaultReply = new Reply(202, "{}", 0);
        assertThatThrownBy(() -> provider.findCharge(UUID.randomUUID()))
                .isInstanceOf(PaymentProviderException.class);

        defaultReply = new Reply(503, "{}", 0);
        assertThatThrownBy(() -> provider.findCharge(UUID.randomUUID()))
                .isInstanceOf(PaymentProviderException.class);
    }

    private HttpPaymentProvider provider(CircuitBreaker circuitBreaker) {
        return new HttpPaymentProvider(properties(), resilienceConfig.paymentProviderRetry(), circuitBreaker,
                ObservationRegistry.NOOP);
    }

    private PaymentProperties properties() {
        return new PaymentProperties(baseUrl, Duration.ofSeconds(1), Duration.ofMillis(300));
    }

    private static Retry noRetry() {
        return Retry.of("none", RetryConfig.custom().maxAttempts(1).build());
    }

    private void handle(HttpExchange exchange) throws IOException {
        receivedKeys.add(exchange.getRequestHeaders().getFirst(HttpPaymentProvider.IDEMPOTENCY_KEY_HEADER));
        receivedBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Reply reply = replies.poll();
        if (reply == null) {
            reply = defaultReply;
        }
        try {
            Thread.sleep(reply.delayMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        byte[] bytes = reply.body().getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        try (OutputStream out = exchange.getResponseBody()) {
            exchange.sendResponseHeaders(reply.status(), bytes.length);
            out.write(bytes);
        } catch (IOException ignored) {
            // İstemci zaman aşımında bağlantıyı kapatmış olabilir.
        }
    }

    private static ChargeCommand command(UUID paymentId) {
        return new ChargeCommand(paymentId, "ORD-1", new BigDecimal("150.00"), "TRY", "4242424242424242");
    }

    private record Reply(int status, String body, long delayMillis) {
    }
}
