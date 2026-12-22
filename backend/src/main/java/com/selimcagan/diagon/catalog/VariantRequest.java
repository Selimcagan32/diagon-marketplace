package com.selimcagan.diagon.catalog;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Varyant ekleme ve güncelleme isteği.
 */
public record VariantRequest(
        @NotBlank(message = "SKU boş olamaz")
        @Size(max = 64, message = "SKU en fazla 64 karakter olabilir")
        // Boş SKU yalnızca "boş olamaz" hatasını alsın diye desen boş metni de kabul eder.
        @Pattern(regexp = "^[A-Za-z0-9-]*$", message = "SKU sadece harf, rakam ve tire içerebilir")
        String sku,

        @NotBlank(message = "Varyant adı boş olamaz")
        @Size(max = 100, message = "Varyant adı en fazla 100 karakter olabilir")
        String name,

        @NotNull(message = "Fiyat boş olamaz")
        @DecimalMin(value = "0.01", message = "Fiyat 0'dan büyük olmalı")
        @Digits(integer = 10, fraction = 2, message = "Fiyat en fazla 2 ondalık basamak içerebilir")
        BigDecimal price,

        @Size(max = 20, message = "En fazla 20 varyant özelliği girilebilir")
        Map<@Pattern(regexp = ProductCreateRequest.ATTRIBUTE_KEY, message = "Özellik adı geçersiz") String,
                @AttributeValue Object> attributes
) {
}
