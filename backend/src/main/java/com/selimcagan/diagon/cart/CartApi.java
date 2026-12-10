package com.selimcagan.diagon.cart;

import java.util.Map;
import java.util.UUID;

/**
 * Sepet modülünün dışarıya açtığı işlemler.
 * Diğer modüller (order) Redis'i bilmeden bu arayüzü çağırır.
 */
public interface CartApi {

    /** Kullanıcı sepetindeki kalemler (varyant kimliği → adet); sepet yoksa boş. */
    Map<UUID, Integer> getUserCartItems(UUID userId);

    /** Kullanıcı sepetini boşaltır (sipariş verildikten sonra). */
    void clearUserCart(UUID userId);
}
