package com.selimcagan.diagon.stock;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Stok modülünün dışarıya açtığı işlemler.
 * Diğer modüller (catalog, order) stok tablolarına değil bu arayüze başvurur.
 */
public interface StockApi {

    /** Varyantın stok durumu. Stok kaydı yoksa her şey 0 döner. */
    StockLevel getLevel(UUID variantId);

    /** Birden çok varyantın stok durumu tek sorguda (varyant kimliği → durum); kaydı olmayan varyant 0 döner. */
    Map<UUID, StockLevel> getLevels(Collection<UUID> variantIds);

    /**
     * Depodaki toplam adedi ayarlar; kayıt yoksa oluşturur.
     * Ayrılmış adedin altına inilirse BusinessException fırlatır.
     */
    StockLevel setQuantity(UUID variantId, int quantity);

    /**
     * Sipariş için adetleri ayırır (varyant kimliği → adet). Ya hepsi ayrılır ya hiçbiri:
     * bir varyantta stok yetmezse BusinessException fırlatılır ve hiçbir şey değişmez.
     * Çağıranın transaction'ına katılır; sipariş kaydı ile rezervasyon birlikte yazılır ya da birlikte geri alınır.
     */
    void reserve(UUID orderId, Map<UUID, Integer> items);

    /** Ödeme geldi: ayrılan adetler depodan düşer. Tekrar çağrılırsa bir şey değişmez. */
    void commit(UUID orderId);

    /** Sipariş iptal edildi ya da süre doldu: ayrılan adetler satışa döner. Tekrar çağrılırsa bir şey değişmez. */
    void release(UUID orderId);

    /**
     * Siparişin stoğu verilen ana kadar ayrılmış kalacak mı? Bütün rezervasyonlar ACTIVE ve
     * süreleri o andan sonra doluyorsa true döner. Rezervasyon yoksa, kesinleşmiş, serbest kalmış
     * ya da süresi o ana kadar doluyorsa false döner.
     */
    boolean isReservedUntil(UUID orderId, Instant until);

    /**
     * Ödeme süresi dolmuş, stoğu hâlâ ayrılmış (ACTIVE) siparişlerin kimlikleri.
     * Süresi en önce dolan önce gelir; en fazla limit kadar döner.
     */
    List<UUID> findOrdersWithExpiredReservations(Instant now, int limit);
}
