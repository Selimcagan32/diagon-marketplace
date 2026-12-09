package com.selimcagan.diagon.cart;

import java.util.UUID;

/**
 * Sepetin sahibi: ya misafir (tarayıcıda saklanan sepet kimliği) ya da giriş yapmış kullanıcı (token'daki sub).
 * İki tür ayrı Redis anahtarında durur, birbirine karışmaz.
 */
public record CartOwner(UUID id, boolean guest) {

    public static CartOwner guest(UUID cartId) {
        return new CartOwner(cartId, true);
    }

    public static CartOwner user(UUID userId) {
        return new CartOwner(userId, false);
    }

    /** Örnek: cart:guest:3f2a... ya da cart:user:9b1c... */
    String redisKey() {
        return (guest ? "cart:guest:" : "cart:user:") + id;
    }
}
