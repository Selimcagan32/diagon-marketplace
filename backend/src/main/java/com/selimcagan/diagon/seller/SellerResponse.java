package com.selimcagan.diagon.seller;

import java.time.Instant;
import java.util.UUID;

/**
 * API'nin döndürdüğü satıcı başvurusu bilgisi.
 */
public record SellerResponse(
        UUID id,
        String storeName,
        String description,
        String phone,
        SellerStatus status,
        String rejectionReason,
        Instant reviewedAt,
        Instant createdAt
) {

    public static SellerResponse from(Seller seller) {
        return new SellerResponse(
                seller.getId(),
                seller.getStoreName(),
                seller.getDescription(),
                seller.getPhone(),
                seller.getStatus(),
                seller.getRejectionReason(),
                seller.getReviewedAt(),
                seller.getCreatedAt());
    }
}
