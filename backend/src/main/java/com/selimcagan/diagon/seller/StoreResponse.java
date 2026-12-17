package com.selimcagan.diagon.seller;

import java.time.Instant;
import java.util.UUID;

/**
 * Herkese açık mağaza bilgisi. Telefon ve başvuru ayrıntıları gibi sadece satıcıyı ve admini ilgilendiren alanlar yoktur.
 * Mağazanın ürünleri ürün listesinden sellerId süzgeciyle okunur.
 */
public record StoreResponse(
        UUID id,
        String slug,
        String storeName,
        String description,
        String city,
        boolean official,
        String logoUrl,
        Instant joinedAt
) {

    public static StoreResponse from(Seller seller) {
        return new StoreResponse(
                seller.getId(),
                seller.getSlug(),
                seller.getStoreName(),
                seller.getDescription(),
                seller.getCity(),
                seller.isOfficial(),
                seller.getLogoUrl(),
                seller.getCreatedAt());
    }
}
