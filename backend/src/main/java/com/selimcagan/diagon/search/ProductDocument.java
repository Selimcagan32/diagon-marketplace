package com.selimcagan.diagon.search;

import com.selimcagan.diagon.catalog.ProductChangedEvent;

import java.math.BigDecimal;
import java.text.Collator;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Ürün indeksindeki belge; alanları search/product-index.json ile birebir aynıdır
 * (indeks "strict": tanımsız alan gelirse yazma reddedilir).
 *
 * @param extraCategoryIds ana kategori dışında listelendiği kategoriler (kategori süzgecinde sayılır)
 * @param brand     "marka" özelliği; yoksa null
 * @param author    kitapta "yazar" özelliği; yoksa null
 * @param categories ürünün kategorilerinin ve üst kategorilerinin adları ("kitap" araması romanları da bulur)
 * @param minPrice  en ucuz varyantın fiyatı (listede gösterilen fiyat)
 * @param updatedAt olayın oluştuğu an (ISO-8601)
 * @param createdAt ürünün eklendiği an (ISO-8601, "en yeni" sıralaması); eski olaylarda null
 * @param nameSort  adın Türkçe sıralama anahtarı ("ada göre" sıralama); bkz. {@link #sortKey(String)}
 */
public record ProductDocument(UUID productId, UUID sellerId, UUID categoryId, List<UUID> extraCategoryIds,
                              String name, String brand, String author, List<String> categories,
                              String description, String imageUrl, BigDecimal minPrice, String updatedAt,
                              String createdAt, String nameSort) {

    private static final String BRAND_ATTRIBUTE = "marka";
    private static final String AUTHOR_ATTRIBUTE = "yazar";

    static ProductDocument from(ProductChangedEvent event, List<String> categoryNames) {
        BigDecimal minPrice = event.variants().stream()
                .map(ProductChangedEvent.Variant::price)
                .min(Comparator.naturalOrder())
                .orElse(null);
        Object brand = attribute(event, BRAND_ATTRIBUTE);
        Object author = attribute(event, AUTHOR_ATTRIBUTE);
        return new ProductDocument(event.productId(), event.sellerId(), event.categoryId(),
                event.extraCategoryIds(), event.name(),
                brand == null ? null : brand.toString(), author == null ? null : author.toString(), categoryNames,
                event.description(), event.imageUrl(), minPrice,
                event.occurredAt().toString(), event.createdAt() == null ? null : event.createdAt().toString(),
                sortKey(event.name()));
    }

    private static Object attribute(ProductChangedEvent event, String key) {
        return event.attributes() == null ? null : event.attributes().get(key);
    }

    /**
     * Türkçe alfabe sırasını taşıyan anahtar: "Saat" &lt; "Şapka" &lt; "Zarf". Keyword alanı bayt bayt
     * karşılaştırıldığından ad olduğu gibi yazılsaydı Ş, Z'den sonra gelirdi. Collator'ın ürettiği
     * anahtar bayt sırasıyla alfabe sırasını verir; onaltılık yazımı bu sırayı korur.
     */
    static String sortKey(String name) {
        Collator collator = Collator.getInstance(Locale.forLanguageTag("tr"));
        return HexFormat.of().formatHex(collator.getCollationKey(name).toByteArray());
    }
}
