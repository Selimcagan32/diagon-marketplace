package com.selimcagan.diagon.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

/**
 * Varyant tablosuna doğrudan erişim; sepet gibi varyant kimliğiyle gelen okumalar için.
 */
public interface ProductVariantRepository extends JpaRepository<ProductVariant, UUID> {

    /** Ürün aynı sorguda gelir (join fetch); her varyant için ayrı ürün sorgusu atılmaz. */
    @Query("""
            select v from ProductVariant v join fetch v.product p
            where v.id in :ids and p.active = true
            """)
    List<ProductVariant> findPurchasableByIds(@Param("ids") Collection<UUID> ids);
}
