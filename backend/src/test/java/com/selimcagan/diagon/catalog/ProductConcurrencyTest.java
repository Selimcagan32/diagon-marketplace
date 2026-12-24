package com.selimcagan.diagon.catalog;

import com.selimcagan.diagon.common.exception.BusinessException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Aynı ürünü iki istek aynı anda değiştirirse ne olur? Test kasıtlı olarak @Transactional değildir:
 * iki istek gerçek ve ayrı transaction'lardır. Kendi eklediği ürünü sonunda siler.
 */
@SpringBootTest
class ProductConcurrencyTest {

    @Autowired
    private ProductService productService;

    @Autowired
    private AdminProductService adminProductService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final UUID sellerId = UUID.randomUUID();
    private UUID categoryId;
    private UUID productId;

    @BeforeEach
    void createProduct() {
        categoryId = productRepository.findAllByActiveTrue().getFirst().getCategoryId();
        productId = productService.create(sellerId, new ProductCreateRequest(categoryId, "İlk ad", null, Map.of(), null,
                List.of(new VariantRequest("TEST-" + UUID.randomUUID(), "Tek", new BigDecimal("10.00"), Map.of())))).id();
    }

    @AfterEach
    void deleteProduct() {
        // Pasif olay ürünü arama indeksinden de siler.
        transactionTemplate.executeWithoutResult(status -> {
            if (productRepository.findById(productId).orElseThrow().isActive()) {
                adminProductService.setActive(productId, false);
            }
        });
        productRepository.deleteById(productId);
    }

    @Test
    void sellerEditDoesNotOverwriteAdminBlock() {
        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> {
            // Satıcının isteği ürünü okudu; kaydetmeden önce admin ürünü satıştan kaldırdı.
            productRepository.findById(productId).orElseThrow();
            CompletableFuture.runAsync(() -> adminProductService.setActive(productId, false)).join();
            productService.update(sellerId, productId, edit("Yeni ad"));
        })).isInstanceOfSatisfying(BusinessException.class,
                ex -> assertThat(ex.getCode()).isEqualTo("PRODUCT_CONCURRENT_UPDATE"));

        ProductResponse product = productService.getOwn(sellerId, productId);
        assertThat(product.blockedByAdmin()).isTrue();
        assertThat(product.active()).isFalse();
        assertThat(product.name()).isEqualTo("İlk ad");
    }

    @Test
    void adminAlsoGetsConflict() {
        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> {
            productRepository.findById(productId).orElseThrow();
            CompletableFuture.runAsync(() -> productService.update(sellerId, productId, edit("Yeni ad"))).join();
            adminProductService.setActive(productId, false);
        })).isInstanceOfSatisfying(BusinessException.class,
                ex -> assertThat(ex.getCode()).isEqualTo("PRODUCT_CONCURRENT_UPDATE"));

        assertThat(productService.getOwn(sellerId, productId).name()).isEqualTo("Yeni ad");
    }

    @Test
    void variantSaveDoesNotReviveProductBlockedByAdmin() {
        UUID variantId = onlyVariantId();
        assertConflict(() -> {
            // Çakışma fark edilmeseydi elindeki eski ürünle "satışta" olayı yazılır, ürün aramaya geri dönerdi.
            CompletableFuture.runAsync(() -> adminProductService.setActive(productId, false)).join();
            productService.updateVariant(sellerId, productId, variantId, variant("20.00"));
        });
        assertThat(onlyVariantPrice()).isEqualByComparingTo("10.00");
    }

    @Test
    void newVariantConflictsWithAdminBlock() {
        assertConflict(() -> {
            CompletableFuture.runAsync(() -> adminProductService.setActive(productId, false)).join();
            productService.addVariant(sellerId, productId, variant("20.00"));
        });
        assertThat(productService.getOwn(sellerId, productId).variants()).hasSize(1);
    }

    @Test
    void variantSavesAtTheSameTimeDoNotOverwriteEachOther() {
        UUID variantId = onlyVariantId();
        assertConflict(() -> {
            CompletableFuture.runAsync(() ->
                    productService.updateVariant(sellerId, productId, variantId, variant("20.00"))).join();
            productService.updateVariant(sellerId, productId, variantId, variant("30.00"));
        });
        assertThat(onlyVariantPrice()).isEqualByComparingTo("20.00");
    }

    @Test
    void editsOneAfterAnotherAreAccepted() {
        productService.update(sellerId, productId, edit("İkinci ad"));
        productService.update(sellerId, productId, edit("Üçüncü ad"));

        assertThat(productService.getOwn(sellerId, productId).name()).isEqualTo("Üçüncü ad");
        assertThat(jdbcTemplate.queryForObject("SELECT version FROM catalog.products WHERE id = ?",
                Long.class, productId)).isEqualTo(2);
    }

    /** Ürünü önce okur, sonra verilen adımları aynı transaction'da çalıştırır; 409 beklenir. */
    private void assertConflict(Runnable steps) {
        assertThatThrownBy(() -> transactionTemplate.executeWithoutResult(status -> {
            productRepository.findById(productId).orElseThrow().getVariants().size();
            steps.run();
        })).isInstanceOfSatisfying(BusinessException.class,
                ex -> assertThat(ex.getCode()).isEqualTo("PRODUCT_CONCURRENT_UPDATE"));
    }

    private UUID onlyVariantId() {
        return productService.getOwn(sellerId, productId).variants().getFirst().id();
    }

    private BigDecimal onlyVariantPrice() {
        return productService.getOwn(sellerId, productId).variants().getFirst().price();
    }

    private static VariantRequest variant(String price) {
        return new VariantRequest("TEST-" + UUID.randomUUID(), "Tek", new BigDecimal(price), Map.of());
    }

    private ProductUpdateRequest edit(String name) {
        return new ProductUpdateRequest(categoryId, name, null, Map.of(), null, true);
    }
}
