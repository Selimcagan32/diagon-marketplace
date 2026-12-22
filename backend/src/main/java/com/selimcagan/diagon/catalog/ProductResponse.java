package com.selimcagan.diagon.catalog;

import com.selimcagan.diagon.seller.StoreSummary;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * API'nin döndürdüğü ürün bilgisi, varyantlarıyla birlikte.
 *
 * @param storeName     satıcının mağaza adı; satıcı bulunamazsa null
 * @param storeSlug     mağaza sayfasının adresi (/magaza/<slug>); satıcı bulunamazsa null
 * @param storeOfficial markanın kendi mağazası mı
 * @param storeLogoUrl  mağaza logosu; yoksa null
 * @param blockedByAdmin admin satıştan kaldırdı mı; true ise satıcı yeniden satışa açamaz
 */
public record ProductResponse(
        UUID id,
        UUID sellerId,
        String storeName,
        String storeSlug,
        boolean storeOfficial,
        String storeLogoUrl,
        UUID categoryId,
        String name,
        String description,
        String imageUrl,
        Map<String, Object> attributes,
        boolean active,
        boolean blockedByAdmin,
        List<VariantResponse> variants,
        Instant createdAt
) {

    public static ProductResponse from(Product product, StoreSummary store) {
        return new ProductResponse(
                product.getId(),
                product.getSellerId(),
                store == null ? null : store.storeName(),
                store == null ? null : store.slug(),
                store != null && store.official(),
                store == null ? null : store.logoUrl(),
                product.getCategoryId(),
                product.getName(),
                product.getDescription(),
                product.getImageUrl(),
                product.getAttributes(),
                product.isActive(),
                product.isBlockedByAdmin(),
                product.getVariants().stream().map(VariantResponse::from).toList(),
                product.getCreatedAt());
    }
}
