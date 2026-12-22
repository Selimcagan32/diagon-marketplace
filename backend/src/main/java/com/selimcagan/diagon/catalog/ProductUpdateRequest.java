package com.selimcagan.diagon.catalog;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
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
        Map<@Pattern(regexp = ProductCreateRequest.ATTRIBUTE_KEY, message = "Özellik adı geçersiz") String,
                @AttributeValue Object> attributes,

        @Size(max = 300, message = "Görsel adresi en fazla 300 karakter olabilir")
        @Pattern(regexp = ProductCreateRequest.IMAGE_URL, message = "Görsel adresi https:// ya da / ile başlamalı")
        String imageUrl,

        @NotNull(message = "Aktiflik durumu girilmeli")
        Boolean active
) {
}
