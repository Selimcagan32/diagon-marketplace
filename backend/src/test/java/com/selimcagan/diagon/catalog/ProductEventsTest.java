package com.selimcagan.diagon.catalog;

import com.selimcagan.diagon.common.outbox.Topics;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Ürün değişiklikleri product.changed olayını, ürünün son haliyle outbox'a yazar.
 * Gerçek veritabanıyla çalışır; değişiklikler transaction ile geri alınır.
 */
@SpringBootTest
@Transactional
class ProductEventsTest {

    @Autowired
    private ProductService productService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JsonMapper jsonMapper;

    private final UUID sellerId = UUID.randomUUID();
    private UUID categoryId;
    private UUID productId;

    @BeforeEach
    void createProduct() {
        categoryId = jdbcTemplate.queryForObject("""
                SELECT id FROM catalog.categories c
                WHERE NOT EXISTS (SELECT 1 FROM catalog.categories child WHERE child.parent_id = c.id)
                ORDER BY id LIMIT 1
                """, UUID.class);
        productId = productService.create(sellerId, new ProductCreateRequest(categoryId, "Olay Deneme Kupası",
                "Seramik kupa", Map.of("malzeme", "seramik"), "/images/products/kupa.webp",
                List.of(new VariantRequest("EVT-" + UUID.randomUUID().toString().substring(0, 8), "Beyaz",
                        new BigDecimal("150.00"), Map.of())))).id();
    }

    @Test
    void createdProductWritesFullSnapshot() {
        List<JsonNode> events = events();
        assertThat(events).hasSize(1);

        JsonNode event = events.getFirst();
        assertThat(event.get("productId").asString()).isEqualTo(productId.toString());
        assertThat(event.get("sellerId").asString()).isEqualTo(sellerId.toString());
        assertThat(event.get("categoryId").asString()).isEqualTo(categoryId.toString());
        assertThat(event.get("name").asString()).isEqualTo("Olay Deneme Kupası");
        assertThat(event.get("attributes").get("malzeme").asString()).isEqualTo("seramik");
        assertThat(event.get("imageUrl").asString()).isEqualTo("/images/products/kupa.webp");
        assertThat(event.get("active").asBoolean()).isTrue();
        assertThat(event.get("variants")).hasSize(1);
        assertThat(event.get("variants").get(0).get("price").decimalValue()).isEqualByComparingTo("150.00");
    }

    @Test
    void everyChangeWritesLatestState() {
        UUID variantId = productService.addVariant(sellerId, productId,
                new VariantRequest("EVT-" + UUID.randomUUID().toString().substring(0, 8), "Siyah",
                        new BigDecimal("160.00"), Map.of())).id();
        productService.updateVariant(sellerId, productId, variantId,
                new VariantRequest("EVT-" + UUID.randomUUID().toString().substring(0, 8), "Siyah",
                        new BigDecimal("175.00"), Map.of()));
        productService.update(sellerId, productId, new ProductUpdateRequest(categoryId, "Olay Deneme Kupası",
                "Seramik kupa", Map.of(), null, false));

        List<JsonNode> events = events();
        assertThat(events).hasSize(4);

        // Son olay ürünün son halidir: pasif, iki varyantlı, yeni fiyatla.
        JsonNode last = events.getLast();
        assertThat(last.get("active").asBoolean()).isFalse();
        assertThat(last.get("variants")).hasSize(2);
        assertThat(last.get("variants").valueStream()
                .filter(v -> v.get("variantId").asString().equals(variantId.toString()))
                .findFirst().orElseThrow().get("price").decimalValue()).isEqualByComparingTo("175.00");
    }

    /** Bu ürünün olayları, yazılma sırasıyla. Anahtar ürün kimliğidir. */
    private List<JsonNode> events() {
        entityManager.flush();
        return jdbcTemplate.queryForList(
                        "SELECT payload::text FROM outbox.events WHERE topic = ? AND message_key = ? "
                                + "ORDER BY position",
                        String.class, Topics.PRODUCT_CHANGED, productId.toString())
                .stream().map(jsonMapper::readTree).toList();
    }
}
