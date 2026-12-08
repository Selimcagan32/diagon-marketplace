package com.selimcagan.diagon.catalog;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Ürün tablosuna erişim. Satıcı sorguları satıcı kimliğini de içerir,
 * böylece bir satıcı başkasının ürününe ulaşamaz.
 */
public interface ProductRepository extends JpaRepository<Product, UUID> {

    /** Varyantlar aynı sorguda gelir; her ürün için ayrı varyant sorgusu atılmaz. */
    @EntityGraph(attributePaths = "variants")
    List<Product> findAllBySellerIdOrderByCreatedAtDesc(UUID sellerId);

    Optional<Product> findByIdAndSellerId(UUID id, UUID sellerId);

    Optional<Product> findByIdAndActiveTrue(UUID id);

    boolean existsByCategoryId(UUID categoryId);
}
