package com.selimcagan.diagon.seller;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Admin'in başvuruyu reddederken yazdığı gerekçe. Başvuran bu gerekçeyi görür.
 */
public record SellerRejectRequest(
        @NotBlank(message = "Red gerekçesi boş olamaz")
        @Size(max = 255, message = "Red gerekçesi en fazla 255 karakter olabilir")
        String reason
) {
}
