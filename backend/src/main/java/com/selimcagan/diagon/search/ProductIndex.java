package com.selimcagan.diagon.search;

import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch.generic.Body;
import org.opensearch.client.opensearch.generic.Request;
import org.opensearch.client.opensearch.generic.Requests;
import org.opensearch.client.opensearch.generic.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;

/**
 * Ürün indeksi. Ayarlar ve alanlar search/product-index.json dosyasındadır:
 * Türkçe analiz (küçük harf, etkisiz kelimeler, kök bulma) ve aynı metnin Türkçe karaktersiz
 * hali ("folded" alt alanı; "kulaklik" yazan da "kulaklık"ı bulur).
 *
 * İndeks uygulama açılınca yoksa oluşturulur. OpenSearch kapalıysa uygulama yine açılır;
 * sadece arama çalışmaz (indeks, bir sonraki açılışta ya da ilk yazmada oluşturulur).
 */
@Component
public class ProductIndex {

    private static final Logger log = LoggerFactory.getLogger(ProductIndex.class);
    private static final String DEFINITION = "search/product-index.json";

    private final OpenSearchClient client;
    private final String name;

    public ProductIndex(OpenSearchClient client, SearchProperties properties) {
        this.client = client;
        this.name = properties.productIndex();
    }

    public String name() {
        return name;
    }

    @EventListener(ApplicationReadyEvent.class)
    void createOnStartup() {
        try {
            ensureExists();
        } catch (IOException | RuntimeException e) {
            log.warn("Ürün indeksi oluşturulamadı ({}); arama OpenSearch açılana kadar çalışmaz: {}",
                    name, e.getMessage());
        }
    }

    /**
     * İndeks yoksa oluşturur, varsa dokunmaz; kaç kez çağrılırsa çağrılsın sonuç aynıdır.
     *
     * @return indeks bu çağrıda oluşturulduysa true
     */
    public boolean ensureExists() throws IOException {
        if (client.indices().exists(e -> e.index(name)).value()) {
            return false;
        }
        Request request = Requests.builder()
                .method("PUT")
                .endpoint("/" + name)
                .body(Body.from(readDefinition(), "application/json"))
                .build();
        try (Response response = client.generic().execute(request)) {
            if (response.getStatus() == 200) {
                log.info("Ürün indeksi oluşturuldu: {}", name);
                return true;
            }
            String body = response.getBody().map(Body::bodyAsString).orElse("");
            // Aynı anda açılan ikinci kopya indeksi bizden önce oluşturmuş olabilir.
            if (response.getStatus() == 400 && body.contains("resource_already_exists_exception")) {
                return false;
            }
            throw new IOException("İndeks oluşturulamadı (" + response.getStatus() + "): " + body);
        }
    }

    private static byte[] readDefinition() {
        try (InputStream in = new ClassPathResource(DEFINITION).getInputStream()) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(DEFINITION + " okunamadı", e);
        }
    }
}
