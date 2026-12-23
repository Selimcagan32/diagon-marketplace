package com.selimcagan.diagon.common.validation;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Satıcının girebildiği görsel adresleri. */
class ImageUrlTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private record Form(@ImageUrl String url) {
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/images/products/kupa.webp",
            "https://images.unsplash.com/photo-123?w=800&q=80",
            "https://upload.wikimedia.org/wikipedia/commons/a/a1/Mug.jpg"})
    void siteImagesAndAllowedHostsAreAccepted(String url) {
        assertThat(validator.validate(new Form(url))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "",
            "https://evil.example/kupa.png",
            "//evil.example/images/kupa.png",
            "/\\evil.example/kupa.png",
            "http://images.unsplash.com/photo-123",
            "https://images.unsplash.com.evil.example/a.png",
            "https://images.unsplash.com@evil.example/a.png",
            "https://evil.example/https://images.unsplash.com/a.png",
            "https://imagesXunsplash.com/a.png",
            "/images/../api/v1/me",
            "/api/v1/me",
            "javascript:alert(1)"})
    void otherAddressesAreRejected(String url) {
        assertThat(validator.validate(new Form(url))).hasSize(1);
    }

    @Test
    void emptyFieldIsAllowedAndLongAddressIsRejectedOnce() {
        assertThat(validator.validate(new Form(null))).isEmpty();
        assertThat(validator.validate(new Form("https://evil.example/" + "a".repeat(300)))).hasSize(1);
    }
}
