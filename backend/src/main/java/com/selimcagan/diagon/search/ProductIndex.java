package com.selimcagan.diagon.search;

import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch.generic.Body;
import org.opensearch.client.opensearch.generic.Request;
import org.opensearch.client.opensearch.generic.Requests;
import org.opensearch.client.opensearch.generic.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Ürün indeksi. Ayarlar ve alanlar search/product-index.json dosyasındadır:
 * Türkçe analiz (küçük harf, etkisiz kelimeler, kök bulma) ve aynı metnin Türkçe karaktersiz
 * hali ("folded" alt alanı; "kulaklik" yazan da "kulaklık"ı bulur). Folded alanda harfler kök
 * bulmadan önce sadeleşir; "Yüzüklerin" ile "yuzuklerin" aynı köke iner.
 *
 * Bu dosya değişirse var olan indeks kendiliğinden güncellenmez: indeks silinir, uygulama açılışta
 * yeni ayarlarla oluşturup katalogdan doldurur.
 *
 * İndeks uygulama açılınca (ProductIndexInitializer) ya da ilk yazmadan önce (ProductIndexConsumer)
 * yoksa oluşturulur.
 */
@Component
public class ProductIndex {

    private static final Logger log = LoggerFactory.getLogger(ProductIndex.class);
    private static final String DEFINITION = "search/product-index.json";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final OpenSearchClient client;
    private final String name;
    /** Var olan indeksin alan tanımları bu süreçte güncellendi mi (her olayda tekrar istek atılmasın). */
    private final AtomicBoolean mappingUpdated = new AtomicBoolean();

    public ProductIndex(OpenSearchClient client, SearchProperties properties) {
        this.client = client;
        this.name = properties.productIndex();
    }

    public String name() {
        return name;
    }

    /**
     * İndeks yoksa oluşturur. Varsa, tanımdaki yeni alanları ekler (süreç başına bir kez);
     * kaç kez çağrılırsa çağrılsın sonuç aynıdır.
     *
     * @return indeks bu çağrıda oluşturulduysa true
     */
    public boolean ensureExists() throws IOException {
        if (client.indices().exists(e -> e.index(name)).value()) {
            if (!mappingUpdated.get()) {
                updateMapping();
                mappingUpdated.set(true);
            }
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

    /**
     * Tanımdaki alanları var olan indekse yazar. OpenSearch yeni alan eklemeye izin verir, var olan alanın
     * türünü değiştirmeye izin vermez; böylece yeni bir alan eklendiğinde indeksi silip baştan doldurmak gerekmez.
     */
    void updateMapping() throws IOException {
        byte[] mappings = JSON.writeValueAsBytes(JSON.readTree(readDefinition()).get("mappings"));
        Request request = Requests.builder()
                .method("PUT")
                .endpoint("/" + name + "/_mapping")
                .body(Body.from(mappings, "application/json"))
                .build();
        try (Response response = client.generic().execute(request)) {
            if (response.getStatus() != 200) {
                String body = response.getBody().map(Body::bodyAsString).orElse("");
                throw new IOException("İndeks alanları güncellenemedi (" + response.getStatus() + "): " + body);
            }
        }
    }

    static byte[] readDefinition() {
        try (InputStream in = new ClassPathResource(DEFINITION).getInputStream()) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(DEFINITION + " okunamadı", e);
        }
    }
}
