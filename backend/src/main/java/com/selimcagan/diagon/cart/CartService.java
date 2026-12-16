package com.selimcagan.diagon.cart;

import com.selimcagan.diagon.catalog.CatalogApi;
import com.selimcagan.diagon.catalog.VariantInfo;
import com.selimcagan.diagon.common.exception.BusinessException;
import com.selimcagan.diagon.common.exception.NotFoundException;
import com.selimcagan.diagon.seller.SellerApi;
import com.selimcagan.diagon.stock.StockApi;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Sepet iş kuralları. Sepet Redis'te sadece "varyant → adet" olarak durur;
 * fiyat, ad ve stok her okumada katalog ve stok modüllerinden alınır.
 * Sepete eklemek stok ayırmaz; stok sipariş anında ayrılır.
 */
@Service
public class CartService implements CartApi {

    /** Bir kalemden en fazla bu kadar alınabilir. */
    public static final int MAX_QUANTITY_PER_ITEM = 10;

    /** Sepette en fazla bu kadar farklı varyant olabilir. */
    public static final int MAX_ITEMS = 50;

    private final CartStore store;
    private final CatalogApi catalogApi;
    private final StockApi stockApi;
    private final SellerApi sellerApi;

    public CartService(CartStore store, CatalogApi catalogApi, StockApi stockApi, SellerApi sellerApi) {
        this.store = store;
        this.catalogApi = catalogApi;
        this.stockApi = stockApi;
        this.sellerApi = sellerApi;
    }

    /**
     * Sepeti güncel fiyat ve stokla döner. Ürünü pasife alınmış ya da silinmiş varyantlar
     * sepetten temizlenir.
     */
    public CartResponse get(CartOwner owner) {
        Map<UUID, Integer> items = store.items(owner);
        Map<UUID, VariantInfo> variants = catalogApi.findPurchasableVariants(items.keySet());
        Map<UUID, String> storeNames = sellerApi.findStoreNames(
                variants.values().stream().map(VariantInfo::sellerId).collect(Collectors.toSet()));
        List<CartItemResponse> responses = new ArrayList<>();
        items.forEach((variantId, quantity) -> {
            VariantInfo variant = variants.get(variantId);
            if (variant == null) {
                store.remove(owner, variantId);
                return;
            }
            responses.add(CartItemResponse.of(variant, storeNames.get(variant.sellerId()), quantity,
                    available(variantId)));
        });
        return CartResponse.of(owner, responses);
    }

    /** Verilen adet sepetteki adede eklenir; toplam hem kalem sınırını hem stoğu aşamaz. */
    public CartResponse addItem(CartOwner owner, UUID variantId, int quantity) {
        requirePurchasable(variantId);
        Map<UUID, Integer> items = store.items(owner);
        int current = items.getOrDefault(variantId, 0);
        if (current == 0 && items.size() >= MAX_ITEMS) {
            throw new BusinessException("CART_FULL", "Sepette en fazla " + MAX_ITEMS + " farklı ürün olabilir");
        }
        int newQuantity = current + quantity;
        checkQuantity(variantId, newQuantity);
        store.setQuantity(owner, variantId, newQuantity);
        return get(owner);
    }

    /** Sepetteki kalemin adedini ayarlar; kalem sepette yoksa 404. */
    public CartResponse updateItem(CartOwner owner, UUID variantId, int quantity) {
        if (!store.items(owner).containsKey(variantId)) {
            throw new NotFoundException("Ürün sepette yok");
        }
        requirePurchasable(variantId);
        checkQuantity(variantId, quantity);
        store.setQuantity(owner, variantId, quantity);
        return get(owner);
    }

    public CartResponse removeItem(CartOwner owner, UUID variantId) {
        store.remove(owner, variantId);
        return get(owner);
    }

    public void clear(CartOwner owner) {
        store.clear(owner);
    }

    @Override
    public Map<UUID, Integer> getUserCartItems(UUID userId) {
        return store.items(CartOwner.user(userId));
    }

    @Override
    public void clearUserCart(UUID userId) {
        store.clear(CartOwner.user(userId));
    }

    /**
     * Girişte misafir sepeti kullanıcı sepetine katılır: aynı varyantın adetleri toplanır,
     * toplam kalem sınırına ve satılabilir stoğa göre kırpılır. Satılamayan varyantlar ve
     * sepet sınırını aşan yeni kalemler atlanır. Sonunda misafir sepeti silinir.
     */
    public CartResponse merge(UUID userId, UUID guestCartId) {
        CartOwner guest = CartOwner.guest(guestCartId);
        CartOwner user = CartOwner.user(userId);
        Map<UUID, Integer> guestItems = store.items(guest);
        if (guestItems.isEmpty()) {
            return get(user);
        }
        Map<UUID, Integer> userItems = store.items(user);
        Map<UUID, VariantInfo> variants = catalogApi.findPurchasableVariants(guestItems.keySet());

        guestItems.forEach((variantId, guestQuantity) -> {
            if (!variants.containsKey(variantId)) {
                return;
            }
            int current = userItems.getOrDefault(variantId, 0);
            if (current == 0 && userItems.size() >= MAX_ITEMS) {
                return;
            }
            int limit = Math.min(MAX_QUANTITY_PER_ITEM, available(variantId));
            int merged = Math.min(current + guestQuantity, limit);
            if (merged > current) {
                store.setQuantity(user, variantId, merged);
                userItems.put(variantId, merged);
            }
        });
        store.clear(guest);
        return get(user);
    }

    private void requirePurchasable(UUID variantId) {
        if (!catalogApi.findPurchasableVariants(List.of(variantId)).containsKey(variantId)) {
            throw new NotFoundException("Ürün bulunamadı");
        }
    }

    private void checkQuantity(UUID variantId, int quantity) {
        if (quantity > MAX_QUANTITY_PER_ITEM) {
            throw new BusinessException("CART_ITEM_LIMIT",
                    "Bir üründen en fazla " + MAX_QUANTITY_PER_ITEM + " adet alınabilir");
        }
        if (quantity > available(variantId)) {
            throw new BusinessException("INSUFFICIENT_STOCK", "Yeterli stok yok");
        }
    }

    private int available(UUID variantId) {
        return stockApi.getLevel(variantId).available();
    }
}
