package com.selimcagan.diagon.stock;

import java.util.UUID;

/**
 * Stok modülünün dışarıya açtığı işlemler.
 * Diğer modüller (catalog, order) stok tablolarına değil bu arayüze başvurur.
 */
public interface StockApi {

    /** Varyantın stok durumu. Stok kaydı yoksa her şey 0 döner. */
    StockLevel getLevel(UUID variantId);

    /**
     * Depodaki toplam adedi ayarlar; kayıt yoksa oluşturur.
     * Ayrılmış adedin altına inilirse BusinessException fırlatır.
     */
    StockLevel setQuantity(UUID variantId, int quantity);
}
