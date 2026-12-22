package com.selimcagan.diagon.catalog;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Collections;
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
    void shortTextNumberAndBooleanValuesAreAccepted() {
        assertThat(validator.validate(request(Map.of("renk", "x".repeat(200), "sayfaSayisi", 320,
                "agirlik", 1.5, "barkod", 8690000000000L, "kablosuz", true), null))).isEmpty();
    }

    @Test
    void nestedLongOrUnstorableValuesAreRejected() {
        List<Object> invalid = List.of("x".repeat(201), "a\0b", Map.of("a", Map.of("b", 1)), List.of("a", "b"),
                BigInteger.TEN.pow(100), Double.NaN);
        assertThat(invalid).allSatisfy(value ->
                assertThat(validator.validate(request(Map.of("renk", value), null))).hasSize(1));
        assertThat(validator.validate(request(Collections.singletonMap("renk", null), null))).hasSize(1);
    }

    @Test
    void sameRulesApplyToProductUpdateAndVariants() {
        assertThat(validator.validate(new ProductUpdateRequest(UUID.randomUUID(), "Kupa", null,
                Map.of("renk", List.of("a")), null, true))).hasSize(1);
        assertThat(validator.validate(variant(Map.of("beden", "M")))).isEmpty();
        assertThat(validator.validate(variant(Map.of("beden", "x".repeat(201))))).hasSize(1);
        assertThat(validator.validate(variant(Map.of("Beden Adı", "M")))).hasSize(1);
    }

    private static VariantRequest variant(Map<String, Object> attributes) {
        return new VariantRequest("KUPA-1", "Beyaz", new BigDecimal("100.00"), attributes);
    }

    @Test
    void imageMustBeSitePathOrHttpsAddress() {
        assertThat(validator.validate(request(Map.of(), "http://example.com/kupa.png"))).hasSize(1);
        assertThat(validator.validate(request(Map.of(), "javascript:alert(1)"))).hasSize(1);
    }
}
