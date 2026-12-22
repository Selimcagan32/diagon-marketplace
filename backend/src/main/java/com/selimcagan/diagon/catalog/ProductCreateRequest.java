package com.selimcagan.diagon.catalog;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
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
        Map<@Pattern(regexp = ATTRIBUTE_KEY, message = "Özellik adı geçersiz") String,
                @AttributeValue Object> attributes,

        @Size(max = 300, message = "Görsel adresi en fazla 300 karakter olabilir")
        @Pattern(regexp = IMAGE_URL, message = "Görsel adresi https:// ya da / ile başlamalı")
        String imageUrl,

        @NotEmpty(message = "En az bir varyant girilmeli")
        @Size(max = 50, message = "En fazla 50 varyant girilebilir")
        List<@Valid VariantRequest> variants
) {

    /** Özellik anahtarları ASCII ve camelCase tutulur (ör. "marka", "kullanimAlani"); süzgeçler bu anahtarlarla çalışır. */
    static final String ATTRIBUTE_KEY = "^[a-z][a-zA-Z0-9]{0,39}$";

    /** Sitedeki bir görselin yolu (/images/...) ya da https adresi. */
    static final String IMAGE_URL = "^(https://|/)\\S+$";
}
