package com.selimcagan.diagon.seller;

import com.selimcagan.diagon.common.validation.ImageUrl;
import jakarta.validation.constraints.Size;

/**
 * Satıcının değiştirebildiği mağaza bilgileri. Mağaza adı burada yok: ad mağaza sayfasının adresini
 * belirler, değişirse eski bağlantılar kırılır.
 *
 * @param logoUrl sitedeki bir görselin yolu (/images/...) ya da izin verilen bir görsel sitesinin adresi; boşsa logo kaldırılır
 */
public record StoreSettingsRequest(
        @Size(max = 500, message = "Açıklama en fazla 500 karakter olabilir")
        String description,

        @Size(max = 50, message = "Şehir en fazla 50 karakter olabilir")
        String city,

        @ImageUrl
        String logoUrl
) {
}
