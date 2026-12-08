package com.selimcagan.diagon.catalog;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Map;
import java.util.UUID;

/**
 * Ürün bilgilerini güncelleme isteği. Varyantlar ayrı adreslerden yönetilir.
 * active=false olan ürün müşterilere görünmez.
 */
public record ProductUpdateRequest(
        @NotNull(message = "Kategori seçilmeli")
        UUID categoryId,

        @NotBlank(message = "Ürün adı boş olamaz")
        @Size(max = 200, message = "Ürün adı en fazla 200 karakter olabilir")
        String name,

        @Size(max = 2000, message = "Açıklama en fazla 2000 karakter olabilir")
        String description,

        @Size(max = 30, message = "En fazla 30 ürün özelliği girilebilir")
        Map<String, Object> attributes,

        @NotNull(message = "Aktiflik durumu girilmeli")
        Boolean active
) {
}
