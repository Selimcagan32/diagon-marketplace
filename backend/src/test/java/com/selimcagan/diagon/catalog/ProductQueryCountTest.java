package com.selimcagan.diagon.catalog;

import jakarta.persistence.EntityManager;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Ürün listeleri kaç sorguyla okunuyor? Her ürün için ayrı sorgu atılmamalı (N+1): ürünler ve varyantları
 * tek sorguda, ek kategoriler 50 üründe bir sorguda gelir. Birden çok ek kategori varyantları çoğaltmamalı.
 * Eklenen ürünler test sonunda geri alınır.
 */
@SpringBootTest
@Transactional
class ProductQueryCountTest {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private VariantQueryService variantQueryService;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final UUID sellerId = UUID.randomUUID();
    private Statistics statistics;

    /** Üç ürün; her birinin iki varyantı ve iki ek kategorisi var. */
    @BeforeEach
    void createProducts() {
        List<UUID> categoryIds = jdbcTemplate.queryForList("SELECT id FROM catalog.categories LIMIT 3", UUID.class);
        for (int i = 0; i < 3; i++) {
            Product product = new Product(sellerId, categoryIds.get(0), "Ürün " + i, null, Map.of(), null);
            product.addVariant("TEST-" + UUID.randomUUID(), "A", new BigDecimal("10.00"), Map.of());
            product.addVariant("TEST-" + UUID.randomUUID(), "B", new BigDecimal("20.00"), Map.of());
            UUID id = productRepository.saveAndFlush(product).getId();
            for (UUID extra : categoryIds.subList(1, 3)) {
                jdbcTemplate.update("INSERT INTO catalog.product_extra_categories (product_id, category_id) VALUES (?, ?)",
                        id, extra);
            }
        }
        entityManager.clear();
        statistics = entityManager.getEntityManagerFactory().unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
    }

    @AfterEach
    void disableStatistics() {
        statistics.setStatisticsEnabled(false);
    }

    @Test
    void sellerListReadsExtraCategoriesInOneMoreQuery() {
        List<Product> products = productRepository.findAllBySellerIdOrderByCreatedAtDesc(sellerId);

        assertThat(products).hasSize(3).allSatisfy(product -> {
            assertThat(product.getVariants()).extracting(ProductVariant::getName).containsExactlyInAnyOrder("A", "B");
            assertThat(product.getExtraCategoryIds()).hasSize(2);
        });
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(2);
    }

    @Test
    void reindexReadsExtraCategoriesInBatches() {
        List<ProductChangedEvent> snapshots = variantQueryService.findActiveProductSnapshots();

        assertThat(snapshots).hasSizeGreaterThan(3);
        assertThat(snapshots).filteredOn(snapshot -> snapshot.sellerId().equals(sellerId))
                .hasSize(3)
                .allSatisfy(snapshot -> assertThat(snapshot.variants()).hasSize(2));
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1 + Math.ceilDiv(snapshots.size(), 50));
    }
}
