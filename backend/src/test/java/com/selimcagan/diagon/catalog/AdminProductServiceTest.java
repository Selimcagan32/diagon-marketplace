package com.selimcagan.diagon.catalog;

import com.selimcagan.diagon.common.exception.BusinessException;
import com.selimcagan.diagon.common.exception.NotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Admin'in ürün listesi ve satıştan kaldırma; örnek veriyle, değişiklikler geri alınır. */
@SpringBootTest
@Transactional
class AdminProductServiceTest {

    @Autowired
    private AdminProductService adminProductService;

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void deactivatedProductLeavesTheStoreButStaysInTheAdminList() {
        UUID productId = anyActiveProduct();
        long eventsBefore = productEvents(productId);

        adminProductService.setActive(productId, false);

        assertThat(productRepository.findByIdAndActiveTrue(productId)).isEmpty();
        assertThat(productEvents(productId)).isEqualTo(eventsBefore + 1);
        List<AdminProductResponse> inactive = adminProductService.list(null, false, 0, 50).content();
        assertThat(inactive).extracting(AdminProductResponse::id).contains(productId);
        assertThat(adminProductService.list(null, true, 0, 50).content())
                .extracting(AdminProductResponse::id).doesNotContain(productId);
    }

    @Test
    void settingTheSameStatusWritesNoEvent() {
        UUID productId = anyActiveProduct();
        long eventsBefore = productEvents(productId);

        adminProductService.setActive(productId, true);

        assertThat(productEvents(productId)).isEqualTo(eventsBefore);
    }

    @Test
    void sellerCannotReopenProductRemovedByAdmin() {
        Product product = productRepository.findById(anyActiveProduct()).orElseThrow();
        adminProductService.setActive(product.getId(), false);

        assertThatThrownBy(() -> productService.update(product.getSellerId(), product.getId(), edit(product, "Ad", true)))
                .isInstanceOfSatisfying(BusinessException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo("PRODUCT_BLOCKED"));

        // Satışa açmadan düzenleyebilir; engel kalkmaz.
        ProductResponse edited = productService.update(product.getSellerId(), product.getId(),
                edit(product, "Düzeltilmiş ad", false));
        assertThat(edited.name()).isEqualTo("Düzeltilmiş ad");
        assertThat(edited.blockedByAdmin()).isTrue();
    }

    @Test
    void adminReopeningLiftsTheBlock() {
        Product product = productRepository.findById(anyActiveProduct()).orElseThrow();
        adminProductService.setActive(product.getId(), false);

        adminProductService.setActive(product.getId(), true);

        assertThat(productRepository.findByIdAndActiveTrue(product.getId())).isPresent();
        productService.update(product.getSellerId(), product.getId(), edit(product, product.getName(), false));
        ProductResponse reopened = productService.update(product.getSellerId(), product.getId(),
                edit(product, product.getName(), true));
        assertThat(reopened.active()).isTrue();
    }

    @Test
    void adminCanBlockProductTheSellerAlreadyClosed() {
        Product product = productRepository.findById(anyActiveProduct()).orElseThrow();
        productService.update(product.getSellerId(), product.getId(), edit(product, product.getName(), false));
        assertThat(inAdminList(product.getId()).blockedByAdmin()).isFalse();

        adminProductService.setActive(product.getId(), false);

        assertThat(inAdminList(product.getId()).blockedByAdmin()).isTrue();
        assertThat(productService.getOwn(product.getSellerId(), product.getId()).blockedByAdmin()).isTrue();
    }

    @Test
    void searchesByNameIgnoringCaseAndFillsStoreName() {
        List<AdminProductResponse> result = adminProductService.list("GALAXY", null, 0, 50).content();

        assertThat(result).isNotEmpty().allSatisfy(product -> {
            assertThat(product.name()).containsIgnoringCase("galaxy");
            assertThat(product.storeName()).isEqualTo("Samsung Türkiye");
            assertThat(product.minPrice()).isPositive();
        });
    }

    @Test
    void unknownProductIsNotFound() {
        assertThatThrownBy(() -> adminProductService.setActive(UUID.randomUUID(), false))
                .isInstanceOf(NotFoundException.class);
    }

    private AdminProductResponse inAdminList(UUID productId) {
        return adminProductService.list(null, false, 0, 50).content().stream()
                .filter(product -> product.id().equals(productId))
                .findFirst().orElseThrow();
    }

    private static ProductUpdateRequest edit(Product product, String name, boolean active) {
        return new ProductUpdateRequest(product.getCategoryId(), name, product.getDescription(),
                product.getAttributes(), product.getImageUrl(), active);
    }

    private UUID anyActiveProduct() {
        return productRepository.findAllByActiveTrue().getFirst().getId();
    }

    /** Outbox satırı JPA ile yazılır; JdbcTemplate görmeden önce bekleyen değişiklikler veritabanına gönderilir. */
    private long productEvents(UUID productId) {
        productRepository.flush();
        return jdbc.queryForObject(
                "select count(*) from outbox.events where topic = 'product.changed' and message_key = ?",
                Long.class, productId.toString());
    }
}
