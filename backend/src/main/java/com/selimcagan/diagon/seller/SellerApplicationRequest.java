package com.selimcagan.diagon.seller;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Satıcı başvurusu isteği. Başvuranın kimliği burada yoktur; token'dan alınır.
 */
public record SellerApplicationRequest(
        @NotBlank(message = "Mağaza adı boş olamaz")
        @Size(min = 3, max = 100, message = "Mağaza adı 3 ile 100 karakter arasında olmalı")
        String storeName,

        @Size(max = 500, message = "Açıklama en fazla 500 karakter olabilir")
        String description,

        @NotBlank(message = "Telefon boş olamaz")
        @Pattern(regexp = "^\\+?[0-9]{10,15}$", message = "Telefon numarası geçersiz")
        String phone
) {
}
