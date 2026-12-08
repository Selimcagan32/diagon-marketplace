package com.selimcagan.diagon.catalog;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Satıcının yeni ürün isteği. Ürün en az bir varyantla oluşur, çünkü fiyat varyantta durur.
 */
public record ProductCreateRequest(
        @NotNull(message = "Kategori seçilmeli")
        UUID categoryId,

        @NotBlank(message = "Ürün adı boş olamaz")
        @Size(max = 200, message = "Ürün adı en fazla 200 karakter olabilir")
        String name,

        @Size(max = 2000, message = "Açıklama en fazla 2000 karakter olabilir")
        String description,

        @Size(max = 30, message = "En fazla 30 ürün özelliği girilebilir")
        Map<String, Object> attributes,

        @NotEmpty(message = "En az bir varyant girilmeli")
        @Size(max = 50, message = "En fazla 50 varyant girilebilir")
        List<@Valid VariantRequest> variants
) {
}
