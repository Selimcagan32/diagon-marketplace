package com.selimcagan.diagon.cart;

import com.selimcagan.diagon.catalog.VariantInfo;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Sepetteki bir kalem. Fiyat ve ad sepette saklanmaz; her okumada katalogdan güncel gelir.
 *
 * @param storeName satıcının mağaza adı; satıcı bulunamazsa null
 * @param available şu an satılabilir adet; adetten azsa arayüz uyarı gösterir
 */
public record CartItemResponse(
        UUID variantId,
        UUID productId,
        UUID sellerId,
        String storeName,
        String productName,
        String variantName,
        String imageUrl,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal lineTotal,
        int available) {

    static CartItemResponse of(VariantInfo variant, String storeName, int quantity, int available) {
        return new CartItemResponse(variant.variantId(), variant.productId(), variant.sellerId(), storeName,
                variant.productName(), variant.variantName(), variant.imageUrl(), variant.price(), quantity,
                variant.price().multiply(BigDecimal.valueOf(quantity)), available);
    }
}
