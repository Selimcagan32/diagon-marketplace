package com.selimcagan.diagon.seller;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Seller modülünün dışarıya açtığı okuma işlemleri.
 * Diğer modüller (order) satıcı tablosuna değil bu arayüze başvurur.
 */
public interface SellerApi {

    /** Verilen satıcıların mağaza adları (satıcı kimliği → mağaza adı); bulunamayan satıcı sonuçta yer almaz. */
    Map<UUID, String> findStoreNames(Collection<UUID> sellerIds);

    /** Ürün sayfasındaki satıcı kutusu için mağaza bilgisi; satıcı yoksa boş. */
    Optional<StoreSummary> findStore(UUID sellerId);

    /** Onaylı (satış yapabilen) satıcı sayısı; yönetim panelindeki genel bakış için. */
    long countApproved();

    /** Onaylı bütün mağazalar, ada göre; yönetim panelindeki satıcı listesi için. */
    List<StoreResponse> findApprovedStores();
}
