package com.selimcagan.diagon.search;

import com.selimcagan.diagon.catalog.CatalogApi;
import com.selimcagan.diagon.catalog.ProductChangedEvent;
import com.selimcagan.diagon.common.exception.UnprocessableEventException;
import com.selimcagan.diagon.common.outbox.Topics;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch._types.OpenSearchException;
import org.opensearch.client.opensearch._types.VersionType;
import org.opensearch.client.transport.httpclient5.ResponseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * product.changed olayını dinler ve ürünü arama indeksine yazar.
 *
 * Olay en az bir kez gelir; aynı olay iki kez de gelebilir, sırası da bozulabilir
 * (örneğin tüketici yeniden başlayıp konuyu baştan okursa). İkisi de zararsızdır:
 * - Belge, ürün kimliğiyle yazılır. Aynı olay tekrar gelirse aynı belgenin üzerine aynısı yazılır;
 *   ikinci kopya oluşmaz (idempotent tüketici).
 * - Belgenin sürümü olayın oluştuğu andır (external_gte). OpenSearch, indeksteki sürümden eski bir
 *   olayı reddeder; geç gelen eski olay yeni bilginin üzerine yazamaz.
 *
 * Ürün pasife alındıysa ya da satılacak varyantı yoksa belge silinir; aramada çıkmaz.
 * OpenSearch'e yazılamazsa hata fırlar ve olay tekrar denenir (KafkaConsumerConfig);
 * işlenmemiş olay atlanmaz, indeks geride kalsa da sonunda yetişir. Belgenin kendisi geçersizse tekrar
 * denemek işe yaramaz; olay ".dlt" konusuna taşınır.
 */
@Component
public class ProductIndexConsumer {

    private static final Logger log = LoggerFactory.getLogger(ProductIndexConsumer.class);

    /** Tüketici grubu: backend'in bütün kopyaları bu grupta; her olayı gruptan tek kopya işler. */
    static final String GROUP_ID = "diagon-search";

    private static final int CONFLICT = 409;
    private static final int NOT_FOUND = 404;
    private static final int BAD_REQUEST = 400;
    private static final int TOO_LARGE = 413;

    private final OpenSearchClient client;
    private final ProductIndex productIndex;
    private final JsonMapper jsonMapper;
    private final CatalogApi catalogApi;

    public ProductIndexConsumer(OpenSearchClient client, ProductIndex productIndex, JsonMapper jsonMapper,
                                CatalogApi catalogApi) {
        this.client = client;
        this.productIndex = productIndex;
        this.jsonMapper = jsonMapper;
        this.catalogApi = catalogApi;
    }

    /** Ana ve ek kategorilerin adları, üst kategorileriyle; kategori adları olayda yoktur, katalogdan okunur. */
    private List<String> categoryNames(ProductChangedEvent event) {
        List<UUID> ids = new ArrayList<>();
        ids.add(event.categoryId());
        if (event.extraCategoryIds() != null) {
            ids.addAll(event.extraCategoryIds());
        }
        return catalogApi.findCategoryNamesWithAncestors(ids);
    }

    @KafkaListener(topics = Topics.PRODUCT_CHANGED, groupId = GROUP_ID)
    public void onProductChanged(String payload) throws IOException {
        apply(jsonMapper.readValue(payload, ProductChangedEvent.class));
    }

    /** Ürünün olaydaki halini indekse yazar ya da indeksten siler. */
    public void apply(ProductChangedEvent event) throws IOException {
        // İndeks yoksa önce kendi ayarlarıyla oluşturulur; aksi halde OpenSearch indeksi
        // Türkçe analiz olmadan kendiliğinden açardı.
        productIndex.ensureExists();
        String id = event.productId().toString();
        long version = versionOf(event.occurredAt());
        try {
            if (event.active() && !event.variants().isEmpty()) {
                client.index(i -> i.index(productIndex.name())
                        .id(id)
                        .document(ProductDocument.from(event, categoryNames(event)))
                        .version(version)
                        .versionType(VersionType.ExternalGte));
            } else {
                client.delete(d -> d.index(productIndex.name())
                        .id(id)
                        .version(version)
                        .versionType(VersionType.ExternalGte));
            }
        } catch (OpenSearchException e) {
            // İstemci hata cevabını, gövdesine göre bu iki istisnadan biriyle fırlatır.
            if (!isExpected(e.status(), event)) {
                requireRetryable(e.status(), event, e);
                throw e;
            }
        } catch (ResponseException e) {
            if (!isExpected(e.status(), event)) {
                requireRetryable(e.status(), event, e);
                throw e;
            }
        }
    }

    /**
     * 400 ve 413 belgenin kendisiyle ilgilidir, tekrar denenince değişmez. Diğer hatalar (429 yoğunluk,
     * 5xx) geçicidir.
     */
    private static void requireRetryable(int status, ProductChangedEvent event, Exception cause) {
        if (status == BAD_REQUEST || status == TOO_LARGE) {
            throw new UnprocessableEventException("OpenSearch ürün belgesini reddetti: " + event.productId(), cause);
        }
    }

    /**
     * 409: indeksteki belge bu olaydan yeni; eski olay atlanır.
     * 404: silinecek belge zaten yok.
     */
    private static boolean isExpected(int status, ProductChangedEvent event) {
        if (status == CONFLICT) {
            log.debug("Eski ürün olayı atlandı: ürün={}, an={}", event.productId(), event.occurredAt());
            return true;
        }
        return status == NOT_FOUND;
    }

    /** Olayın oluştuğu an, mikrosaniye hassasiyetle; sonra oluşan olayın sürümü daha büyüktür. */
    private static long versionOf(Instant occurredAt) {
        return ChronoUnit.MICROS.between(Instant.EPOCH, occurredAt);
    }
}
