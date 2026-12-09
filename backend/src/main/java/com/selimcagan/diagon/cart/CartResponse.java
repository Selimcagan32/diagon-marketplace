package com.selimcagan.diagon.cart;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * Sepetin tamamı.
 *
 * @param cartId misafir sepetinin kimliği; istemci bunu saklayıp sonraki isteklerde
 *               X-Cart-Id başlığıyla gönderir. Kullanıcı sepetinde null.
 */
public record CartResponse(UUID cartId, List<CartItemResponse> items, int totalQuantity, BigDecimal totalPrice) {

    /** Henüz kimliği olmayan misafirin sepeti. */
    static CartResponse empty() {
        return new CartResponse(null, List.of(), 0, BigDecimal.ZERO);
    }

    static CartResponse of(CartOwner owner, List<CartItemResponse> items) {
        int totalQuantity = items.stream().mapToInt(CartItemResponse::quantity).sum();
        BigDecimal totalPrice = items.stream()
                .map(CartItemResponse::lineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartResponse(owner.guest() ? owner.id() : null, items, totalQuantity, totalPrice);
    }
}
