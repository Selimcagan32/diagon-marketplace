package com.selimcagan.diagon.catalog;

import com.selimcagan.diagon.common.exception.BusinessException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Satıcı ürünü sadece alt kategoriye ekleyebilir; boş SKU tek ve anlaşılır bir hata alır. */
@SpringBootTest
@Transactional
class CategoryLeafTest {

    @Autowired
    private ProductService productService;

    @Autowired
    private JdbcTemplate jdbc;

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private ProductCreateRequest request(UUID categoryId) {
        return new ProductCreateRequest(categoryId, "Yaprak Deneme Ürünü", null, Map.of(), null,
                List.of(new VariantRequest("YAPRAK-" + UUID.randomUUID().toString().substring(0, 8), "Tek",
                        new BigDecimal("100.00"), Map.of())));
    }

    private UUID categoryBySlug(String slug) {
        return jdbc.queryForObject("SELECT id FROM catalog.categories WHERE slug = ?", UUID.class, slug);
    }

    @Test
    void productCannotBeAddedToParentCategory() {
        assertThatThrownBy(() -> productService.create(UUID.randomUUID(), request(categoryBySlug("elektronik"))))
                .isInstanceOf(BusinessException.class)
                .hasMessage("Ürün için bir alt kategori seçin");
    }

    @Test
    void productCanBeAddedToLeafCategory() {
        UUID telefon = jdbc.queryForObject("""
                SELECT c.id FROM catalog.categories c JOIN catalog.categories p ON p.id = c.parent_id
                WHERE p.slug = 'elektronik' AND c.name = 'Telefon'
                """, UUID.class);

        assertThat(productService.create(UUID.randomUUID(), request(telefon)).categoryId()).isEqualTo(telefon);
    }

    @Test
    void blankSkuGetsOnlyTheBlankMessage() {
        var violations = validator.validate(new VariantRequest("", "Tek", new BigDecimal("100.00"), Map.of()));

        assertThat(violations).extracting(violation -> violation.getMessage()).containsExactly("SKU boş olamaz");
    }
}
