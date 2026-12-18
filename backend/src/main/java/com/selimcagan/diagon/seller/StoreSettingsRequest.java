package com.selimcagan.diagon.seller;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Satıcının değiştirebildiği mağaza bilgileri. Mağaza adı burada yok: ad mağaza sayfasının adresini
 * belirler, değişirse eski bağlantılar kırılır.
 *
 * @param logoUrl sitedeki bir görselin yolu (/images/...) ya da https adresi; boşsa logo kaldırılır
 */
public record StoreSettingsRequest(
        @Size(max = 500, message = "Açıklama en fazla 500 karakter olabilir")
        String description,

        @Size(max = 50, message = "Şehir en fazla 50 karakter olabilir")
        String city,

        @Size(max = 300, message = "Logo adresi en fazla 300 karakter olabilir")
        @Pattern(regexp = "^(https://|/)\\S+$", message = "Logo adresi https:// ya da / ile başlamalı")
        String logoUrl
) {
}
