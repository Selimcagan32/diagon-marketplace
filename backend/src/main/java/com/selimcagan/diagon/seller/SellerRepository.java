package com.selimcagan.diagon.seller;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Satıcı tablosuna erişim. Kayıt kimliği kullanıcı kimliğiyle aynı olduğu için
 * "kullanıcının başvurusu" doğrudan findById(userId) ile bulunur.
 */
public interface SellerRepository extends JpaRepository<Seller, UUID> {

    List<Seller> findAllByStatusOrderByCreatedAtAsc(SellerStatus status);

    long countByStatus(SellerStatus status);

    List<Seller> findAllByStatusOrderByStoreNameAsc(SellerStatus status);

    /** Mağaza adı başka bir kullanıcıda var mı (büyük/küçük harf farkı gözetmez). */
    boolean existsByStoreNameIgnoreCaseAndIdNot(String storeName, UUID id);

    boolean existsBySlugAndIdNot(String slug, UUID id);

    Optional<Seller> findBySlugAndStatus(String slug, SellerStatus status);
}
