package com.selimcagan.diagon.payment;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Ödeme sağlayıcısı çağrısı için retry ve devre kesici ayarları.
 *
 * Retry: geçici bir hatada (zaman aşımı, 5xx) en fazla 3 deneme yapılır; denemeler arası
 * 0,5 sn, sonra 1 sn beklenir. Aynı ödeme kimliği idempotency anahtarı olarak gittiği için
 * tekrar deneme ikinci kez para çekmez.
 *
 * Devre kesici: son 10 çağrının en az 5'i yapılmış ve yarısı başarısızsa devre açılır;
 * 30 sn boyunca sağlayıcıya hiç istek gitmez, kullanıcı hemen cevap alır. Süre dolunca
 * 2 deneme çağrısı geçer; başarılıysa devre kapanır, değilse tekrar açılır.
 */
@Configuration
public class PaymentResilienceConfig {

    private static final Logger log = LoggerFactory.getLogger(PaymentResilienceConfig.class);

    static final String NAME = "paymentProvider";

    @Bean
    Retry paymentProviderRetry() {
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(3)
                .intervalFunction(IntervalFunction.ofExponentialBackoff(Duration.ofMillis(500), 2))
                .retryOnException(PaymentProviderException::isTransient)
                .build();
        Retry retry = Retry.of(NAME, config);
        retry.getEventPublisher().onRetry(event -> log.warn("Ödeme sağlayıcısı tekrar deneniyor: deneme {}, neden: {}",
                event.getNumberOfRetryAttempts(), event.getLastThrowable().getMessage()));
        return retry;
    }

    @Bean
    CircuitBreaker paymentProviderCircuitBreaker() {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(30))
                .permittedNumberOfCallsInHalfOpenState(2)
                // Sadece sağlayıcının sağlığını gösteren hatalar sayılır; 4xx bizim hatamızdır, hiç sayılmaz.
                .recordException(PaymentProviderException::isTransient)
                .ignoreException(ex -> ex instanceof PaymentProviderException p && !p.isRetryable())
                .build();
        CircuitBreaker circuitBreaker = CircuitBreaker.of(NAME, config);
        circuitBreaker.getEventPublisher().onStateTransition(event ->
                log.warn("Ödeme sağlayıcısı devre kesicisi: {}", event.getStateTransition()));
        return circuitBreaker;
    }
}
