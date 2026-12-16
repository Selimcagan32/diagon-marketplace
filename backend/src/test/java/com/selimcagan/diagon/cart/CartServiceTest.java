package com.selimcagan.diagon.cart;

import com.selimcagan.diagon.common.exception.BusinessException;
import com.selimcagan.diagon.common.exception.NotFoundException;
import com.selimcagan.diagon.stock.StockApi;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gerçek Redis ve veritabanıyla çalışır. Stok değişiklikleri transaction ile geri alınır,
 * Redis'e yazılan sepetler her testten sonra silinir.
 */
@SpringBootTest
@Transactional
class CartServiceTest {

    /** V10 demo varyantları; ikisinde de 20 adet stok var. */
    private static final UUID IPHONE = UUID.fromString("416e45f5-9401-5837-a14a-53aad40c4424");
    private static final UUID TSHIRT = UUID.fromString("5ccd1e6b-9136-5d21-8c10-62553ab624a6");

    @Autowired
    private CartService cartService;

    @Autowired
    private CartStore cartStore;

    @Autowired
    private StockApi stockApi;

    @Autowired
    private StringRedisTemplate redis;

    private final CartOwner guest = CartOwner.guest(UUID.randomUUID());
    private final CartOwner user = CartOwner.user(UUID.randomUUID());

    @AfterEach
    void cleanUp() {
        cartStore.clear(guest);
        cartStore.clear(user);
    }

    @Test
    void guestCartShowsCurrentPriceAndExpiresInSevenDays() {
        CartResponse cart = cartService.addItem(guest, TSHIRT, 2);

        assertThat(cart.cartId()).isEqualTo(guest.id());
        assertThat(cart.items()).singleElement().satisfies(item -> {
            assertThat(item.quantity()).isEqualTo(2);
            assertThat(item.storeName()).isEqualTo("Yuva Store");
            assertThat(item.unitPrice()).isEqualByComparingTo("349.00");
            assertThat(item.lineTotal()).isEqualByComparingTo("698.00");
        });
        assertThat(cart.totalPrice()).isEqualByComparingTo("698.00");

        Long ttl = redis.getExpire(guest.redisKey());
        assertThat(Duration.ofSeconds(ttl)).isBetween(Duration.ofDays(7).minusMinutes(1), Duration.ofDays(7));
    }

    @Test
    void userCartHasNoExpiry() {
        cartService.addItem(user, TSHIRT, 1);

        assertThat(redis.getExpire(user.redisKey())).isEqualTo(-1L);
        assertThat(cartService.get(user).cartId()).isNull();
    }

    @Test
    void addingSameVariantAddsUpQuantity() {
        cartService.addItem(guest, TSHIRT, 2);

        CartResponse cart = cartService.addItem(guest, TSHIRT, 3);

        assertThat(cart.items()).singleElement().extracting(CartItemResponse::quantity).isEqualTo(5);
    }

    @Test
    void cannotAddMoreThanAvailableStock() {
        stockApi.setQuantity(TSHIRT, 2);

        assertThatThrownBy(() -> cartService.addItem(guest, TSHIRT, 3))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("code", "INSUFFICIENT_STOCK");
        assertThat(cartService.get(guest).items()).isEmpty();
    }

    @Test
    void cannotExceedPerItemLimit() {
        cartService.addItem(guest, TSHIRT, CartService.MAX_QUANTITY_PER_ITEM);

        assertThatThrownBy(() -> cartService.addItem(guest, TSHIRT, 1))
                .isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("code", "CART_ITEM_LIMIT");
    }

    @Test
    void unknownVariantIsRejected() {
        assertThatThrownBy(() -> cartService.addItem(guest, UUID.randomUUID(), 1))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void variantNoLongerSoldIsDroppedOnRead() {
        UUID removedVariant = UUID.randomUUID();
        cartStore.setQuantity(guest, removedVariant, 1);
        cartService.addItem(guest, TSHIRT, 1);

        CartResponse cart = cartService.get(guest);

        assertThat(cart.items()).extracting(CartItemResponse::variantId).containsExactly(TSHIRT);
        assertThat(cartStore.items(guest)).doesNotContainKey(removedVariant);
    }

    @Test
    void mergeAddsGuestItemsToUserCartAndDeletesGuestCart() {
        cartService.addItem(guest, TSHIRT, 2);
        cartService.addItem(guest, IPHONE, 1);
        cartService.addItem(user, TSHIRT, 1);

        CartResponse cart = cartService.merge(user.id(), guest.id());

        assertThat(cartStore.items(user)).containsEntry(TSHIRT, 3).containsEntry(IPHONE, 1);
        assertThat(cart.totalQuantity()).isEqualTo(4);
        assertThat(redis.hasKey(guest.redisKey())).isFalse();
    }

    @Test
    void mergeIsCappedByAvailableStock() {
        cartService.addItem(guest, TSHIRT, 2);
        cartService.addItem(user, TSHIRT, 2);
        stockApi.setQuantity(TSHIRT, 3);

        cartService.merge(user.id(), guest.id());

        assertThat(cartStore.items(user)).containsEntry(TSHIRT, 3);
    }

    @Test
    void mergeWithEmptyGuestCartKeepsUserCart() {
        cartService.addItem(user, TSHIRT, 1);

        CartResponse cart = cartService.merge(user.id(), UUID.randomUUID());

        assertThat(cart.items()).singleElement().extracting(CartItemResponse::quantity).isEqualTo(1);
    }
}
