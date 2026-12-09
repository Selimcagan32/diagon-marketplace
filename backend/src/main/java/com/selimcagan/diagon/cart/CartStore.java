package com.selimcagan.diagon.cart;

import org.springframework.data.redis.core.HashOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Sepetin Redis'teki hali. Her sepet bir hash'tir: alan varyant kimliği, değer adet.
 * Misafir sepeti her yazışta 7 gün daha yaşar; dokunulmazsa Redis onu kendiliğinden siler.
 * Kullanıcı sepetinin süresi yoktur.
 */
@Component
public class CartStore {

    static final Duration GUEST_TTL = Duration.ofDays(7);

    private final StringRedisTemplate redis;
    private final HashOperations<String, String, String> hash;

    public CartStore(StringRedisTemplate redis) {
        this.redis = redis;
        this.hash = redis.opsForHash();
    }

    /** Varyant kimliği → adet; sepet yoksa boş. */
    public Map<UUID, Integer> items(CartOwner owner) {
        Map<UUID, Integer> items = new LinkedHashMap<>();
        hash.entries(owner.redisKey()).forEach((variantId, quantity) ->
                items.put(UUID.fromString(variantId), Integer.parseInt(quantity)));
        return items;
    }

    public void setQuantity(CartOwner owner, UUID variantId, int quantity) {
        hash.put(owner.redisKey(), variantId.toString(), Integer.toString(quantity));
        touch(owner);
    }

    public void remove(CartOwner owner, UUID variantId) {
        hash.delete(owner.redisKey(), variantId.toString());
    }

    public void clear(CartOwner owner) {
        redis.delete(owner.redisKey());
    }

    /** Misafir sepetinin süresi her değişiklikte baştan başlar (kayan süre). */
    private void touch(CartOwner owner) {
        if (owner.guest()) {
            redis.expire(owner.redisKey(), GUEST_TTL);
        }
    }
}
