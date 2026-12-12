package com.selimcagan.logconsumer;

import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch.generic.Body;
import org.opensearch.client.opensearch.generic.Request;
import org.opensearch.client.opensearch.generic.Requests;
import org.opensearch.client.opensearch.generic.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * Günlük log indekslerinin şablonu (index template). Loglar her gün yeni bir indekse yazılır
 * ("logs-backend-2026.12.12"); OpenSearch adı kalıba uyan her yeni indeksi bu şablonun ayarlarıyla açar.
 * Günlük indeks sayesinde eski loglar tek tek değil, bütün gün olarak silinebilir.
 *
 * Alanlar logs-index-template.json dosyasındadır: seviye, logger ve servis adı süzmek için keyword,
 * mesaj tam metin aramak için text. Bilinmeyen metin alanları (MDC'den gelen sipariş kimliği gibi) keyword olur.
 *
 * Şablon ilk yazmadan önce bir kez gönderilir ve her seferinde üzerine yazılır; dosya değişirse
 * yeni ayarlar ertesi günün indeksinden itibaren geçerli olur.
 */
@Component
public class LogIndexTemplate {

    private static final Logger log = LoggerFactory.getLogger(LogIndexTemplate.class);
    private static final String DEFINITION = "logs-index-template.json";

    private final OpenSearchClient client;
    private final String name;
    private final String body;

    private volatile boolean applied;

    public LogIndexTemplate(OpenSearchClient client, LogConsumerProperties properties) {
        this.client = client;
        this.name = properties.indexPrefix();
        this.body = "{\"index_patterns\":[\"" + properties.indexPrefix() + "-*\"],\"template\":" + readDefinition() + "}";
    }

    public String name() {
        return name;
    }

    /** Şablonu bu çalışmada henüz gönderilmediyse gönderir; hata olursa bir sonraki çağrı yeniden dener. */
    public void ensureApplied() throws IOException {
        if (applied) {
            return;
        }
        Request request = Requests.builder()
                .method("PUT")
                .endpoint("/_index_template/" + name)
                .body(Body.from(body.getBytes(StandardCharsets.UTF_8), "application/json"))
                .build();
        try (Response response = client.generic().execute(request)) {
            if (response.getStatus() != 200) {
                String error = response.getBody().map(Body::bodyAsString).orElse("");
                throw new IOException("Log indeks şablonu gönderilemedi (" + response.getStatus() + "): " + error);
            }
        }
        applied = true;
        log.info("Log indeks şablonu hazır: {} ({}-*)", name, name);
    }

    private static String readDefinition() {
        try (InputStream in = new ClassPathResource(DEFINITION).getInputStream()) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(DEFINITION + " okunamadı", e);
        }
    }
}
