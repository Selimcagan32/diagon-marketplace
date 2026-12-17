package com.selimcagan.diagon.catalog;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Satıcının ürün formundan gelen marka, özellik ve görsel adresi kuralları. */
class ProductRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private ProductCreateRequest request(Map<String, Object> attributes, String imageUrl) {
        return new ProductCreateRequest(UUID.randomUUID(), "Kupa", null, attributes, imageUrl,
                List.of(new VariantRequest("KUPA-1", "Beyaz", new BigDecimal("100.00"), Map.of())));
    }

    @Test
    void camelCaseKeysAndSiteOrHttpsImagesAreAccepted() {
        assertThat(validator.validate(request(Map.of("marka", "Nova", "kullanimAlani", "Mutfak"),
                "/images/products/kupa.webp"))).isEmpty();
        assertThat(validator.validate(request(Map.of(), "https://cdn.example.com/kupa.png"))).isEmpty();
        assertThat(validator.validate(request(Map.of(), null))).isEmpty();
    }

    @Test
    void freeTextKeysAreRejected() {
        assertThat(validator.validate(request(Map.of("Kullanım Alanı", "Mutfak"), null))).hasSize(1);
    }

    @Test
    void imageMustBeSitePathOrHttpsAddress() {
        assertThat(validator.validate(request(Map.of(), "http://example.com/kupa.png"))).hasSize(1);
        assertThat(validator.validate(request(Map.of(), "javascript:alert(1)"))).hasSize(1);
    }
}
