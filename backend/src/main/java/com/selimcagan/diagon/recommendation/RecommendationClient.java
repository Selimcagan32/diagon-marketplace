package com.selimcagan.diagon.recommendation;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.micrometer.observation.ObservationRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * ml-service'in öneri adresini çağırır. Çağrı devre kesiciyle sarılır ve hiçbir zaman hata fırlatmaz:
 * ml-service yavaşsa, kapalıysa ya da devre açıksa boş liste döner, ürün sayfası önerisiz açılır.
 *
 * Retry yok: öneri ürün sayfasını bekletmemeli; tek deneme başarısızsa öneri gösterilmez.
 *
 * Devre kesici: son 10 çağrının en az 5'i yapılmış ve yarısı başarısızsa devre açılır; 30 sn boyunca
 * ml-service'e hiç istek gitmez, her ürün sayfası zaman aşımını beklemeden hemen açılır. Süre dolunca
 * 2 deneme çağrısı geçer; başarılıysa devre kapanır, değilse tekrar açılır.
 */
@Component
@EnableConfigurationProperties(RecommendationProperties.class)
public class RecommendationClient {

    private static final Logger log = LoggerFactory.getLogger(RecommendationClient.class);

    static final String NAME = "recommendationService";

    private final RestClient restClient;
    private final CircuitBreaker circuitBreaker;

    @Autowired
    public RecommendationClient(RecommendationProperties properties, ObservationRegistry observationRegistry) {
        this(properties, observationRegistry, defaultCircuitBreaker());
    }

    RecommendationClient(RecommendationProperties properties, ObservationRegistry observationRegistry,
                         CircuitBreaker circuitBreaker) {
        this.circuitBreaker = circuitBreaker;

        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(properties.connectTimeout()).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());

        // Her istek izde ayrı bir adım (span) olur.
        this.restClient = RestClient.builder()
                .baseUrl(properties.serviceUrl())
                .requestFactory(requestFactory)
                .observationRegistry(observationRegistry)
                .build();
    }

    /**
     * Ödeme sağlayıcısınınkiyle aynı eşikler; her türlü hata (zaman aşımı, bağlantı, 4xx, 5xx) sayılır.
     * Bean değil: uygulamada ödeme için ayrı bir CircuitBreaker bean'i var, ikisi karışmasın.
     */
    static CircuitBreaker defaultCircuitBreaker() {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(30))
                .permittedNumberOfCallsInHalfOpenState(2)
                .build();
        CircuitBreaker circuitBreaker = CircuitBreaker.of(NAME, config);
        circuitBreaker.getEventPublisher().onStateTransition(event ->
                log.warn("Öneri servisi devre kesicisi: {}", event.getStateTransition()));
        return circuitBreaker;
    }

    /** Ürünle en çok birlikte alınan ürünlerin kimlikleri, çoktan aza. Hata olursa boş liste. */
    public List<UUID> recommend(UUID productId, int limit) {
        try {
            return circuitBreaker.executeSupplier(() -> send(productId, limit));
        } catch (CallNotPermittedException ex) {
            // Devre açık: ml-service'e istek gönderilmedi. Her sayfa açılışında log yazılmasın diye debug.
            log.debug("Öneri servisi devresi açık, öneri gösterilmiyor: {}", productId);
            return List.of();
        } catch (RuntimeException ex) {
            log.warn("Öneri servisinden cevap alınamadı: {} ({})", productId, ex.getMessage());
            return List.of();
        }
    }

    /** Tek bir HTTP isteği. */
    private List<UUID> send(UUID productId, int limit) {
        RecommendationsResponse response = restClient.get()
                .uri("/recommendations/{productId}?limit={limit}", productId, limit)
                .retrieve()
                .body(RecommendationsResponse.class);
        if (response == null || response.recommendations() == null) {
            return List.of();
        }
        return response.recommendations().stream().map(Recommendation::productId).toList();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record RecommendationsResponse(List<Recommendation> recommendations) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Recommendation(UUID productId, int score) {
    }
}
