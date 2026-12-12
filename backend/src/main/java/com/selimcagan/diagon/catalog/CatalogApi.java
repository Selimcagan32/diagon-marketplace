package com.selimcagan.diagon.catalog;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Katalog modülünün dışarıya açtığı okuma işlemleri.
 * Diğer modüller (cart, order, search) ürün tablolarına değil bu arayüze başvurur.
 */
public interface CatalogApi {

    /**
     * Verilen varyantlardan satılabilir olanları (ürünü aktif) tek sorguda getirir.
     * Bulunamayan ya da pasif ürüne ait varyant sonuçta yer almaz.
     */
    Map<UUID, VariantInfo> findPurchasableVariants(Collection<UUID> variantIds);

    /**
     * Bütün aktif ürünlerin şu anki hali, product.changed olayıyla aynı biçimde
     * (boş arama indeksini baştan doldurmak için).
     */
    List<ProductChangedEvent> findActiveProductSnapshots();
}
