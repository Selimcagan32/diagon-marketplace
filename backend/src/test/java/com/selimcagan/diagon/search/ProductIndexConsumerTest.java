package com.selimcagan.diagon.search;

import com.selimcagan.diagon.catalog.ProductChangedEvent;
import com.selimcagan.diagon.common.exception.UnprocessableEventException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.opensearch.core.GetResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tüketici gerçek OpenSearch'te, test indeksinde denenir. Olaylar Kafka'dan değil doğrudan verilir;
 * tekrar gelen ve sırası bozuk gelen olaylar böylece kesin sırayla denenebilir.
 */
@SpringBootTest(properties = {
        "diagon.search.product-index=" + ProductIndexTest.TEST_INDEX,
        "spring.kafka.listener.auto-startup=false"})
class ProductIndexConsumerTest {

    private static final Instant EARLIER = Instant.parse("2026-12-01T10:00:00.000001Z");
    private static final Instant LATER = EARLIER.plusSeconds(60);
    private static final UUID SELLER = UUID.randomUUID();
    private static final UUID CATEGORY = UUID.randomUUID();

    @Autowired
    private ProductIndexConsumer consumer;

    @Autowired
    private ProductIndex productIndex;

    @Autowired
    private OpenSearchClient client;

    @Autowired
    private JsonMapper jsonMapper;

    private final UUID productId = UUID.randomUUID();

    @BeforeEach
    void freshIndex() throws IOException {
        deleteIndex();
        productIndex.ensureExists();
    }

    @AfterEach
    void deleteIndex() throws IOException {
        client.indices().delete(d -> d.index(ProductIndexTest.TEST_INDEX).ignoreUnavailable(true));
    }

    @Test
    void writesActiveProductWithCheapestPriceAndBrand() throws IOException {
        consumer.apply(event("Sony WH-1000XM6 Kulaklık", true, EARLIER));

        ProductDocument document = find().source();
        assertThat(document.name()).isEqualTo("Sony WH-1000XM6 Kulaklık");
        assertThat(document.brand()).isEqualTo("Sony");
        assertThat(document.minPrice()).isEqualByComparingTo("80.50");
        assertThat(document.categoryId()).isEqualTo(CATEGORY);
        assertThat(document.sellerId()).isEqualTo(SELLER);
    }

    @Test
    void sameEventTwiceLeavesOneDocument() throws IOException {
        ProductChangedEvent event = event("Sony WH-1000XM6 Kulaklık", true, EARLIER);

        consumer.apply(event);
        consumer.apply(event);

        client.indices().refresh(r -> r.index(ProductIndexTest.TEST_INDEX));
        assertThat(client.count(c -> c.index(ProductIndexTest.TEST_INDEX)).count()).isEqualTo(1);
        assertThat(find().source().name()).isEqualTo("Sony WH-1000XM6 Kulaklık");
    }

    @Test
    void olderEventDoesNotOverwriteNewer() throws IOException {
        consumer.apply(event("Yeni ad", true, LATER));
        consumer.apply(event("Eski ad", true, EARLIER));

        assertThat(find().source().name()).isEqualTo("Yeni ad");
    }

    @Test
    void deactivatedProductIsRemovedAndOlderEventDoesNotBringItBack() throws IOException {
        consumer.apply(event("Sony WH-1000XM6 Kulaklık", true, EARLIER));
        consumer.apply(event("Sony WH-1000XM6 Kulaklık", false, LATER));
        assertThat(find().found()).isFalse();

        consumer.apply(event("Sony WH-1000XM6 Kulaklık", true, EARLIER));
        assertThat(find().found()).isFalse();
    }

    @Test
    void productWithoutVariantsIsNotIndexed() throws IOException {
        consumer.apply(new ProductChangedEvent(productId, SELLER, CATEGORY, List.of(), "Varyantsız ürün", null,
                Map.of(), null, true, List.of(), EARLIER, EARLIER));

        assertThat(find().found()).isFalse();
    }

    @Test
    void listenerReadsEventFromJson() throws IOException {
        consumer.onProductChanged(jsonMapper.writeValueAsString(event("Sony WH-1000XM6 Kulaklık", true, EARLIER)));

        assertThat(find().source().name()).isEqualTo("Sony WH-1000XM6 Kulaklık");
    }

    @Test
    void eventWrittenBeforeExtraCategoriesIsRead() throws IOException {
        // Ek kategori alanı eklenmeden önce Kafka'ya yazılmış bir olay.
        ObjectNode json = (ObjectNode) jsonMapper.valueToTree(event("Sony WH-1000XM6 Kulaklık", true, EARLIER));
        json.remove("extraCategoryIds");

        consumer.onProductChanged(jsonMapper.writeValueAsString(json));

        assertThat(find().source().extraCategoryIds()).isEmpty();
    }

    @Test
    void documentRejectedByOpenSearchIsNotRetryable() {
        // 1970'ten önceki an eksi sürüm numarası verir; OpenSearch bunu 400 ile reddeder.
        ProductChangedEvent invalid = event("Sony WH-1000XM6 Kulaklık", true, Instant.parse("1960-01-01T00:00:00Z"));

        assertThatThrownBy(() -> consumer.apply(invalid)).isInstanceOf(UnprocessableEventException.class);
    }

    private ProductChangedEvent event(String name, boolean active, Instant occurredAt) {
        List<ProductChangedEvent.Variant> variants = List.of(
                new ProductChangedEvent.Variant(UUID.randomUUID(), "SKU-1", "Siyah", new BigDecimal("100.00")),
                new ProductChangedEvent.Variant(UUID.randomUUID(), "SKU-2", "Beyaz", new BigDecimal("80.50")));
        return new ProductChangedEvent(productId, SELLER, CATEGORY, List.of(), name, "Kablosuz kulak üstü kulaklık",
                Map.of("marka", "Sony"), "/images/products/test.webp", active, variants, occurredAt, occurredAt);
    }

    private GetResponse<ProductDocument> find() throws IOException {
        return client.get(g -> g.index(ProductIndexTest.TEST_INDEX).id(productId.toString()), ProductDocument.class);
    }
}
