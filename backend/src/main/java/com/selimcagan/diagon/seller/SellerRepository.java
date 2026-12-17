package com.selimcagan.diagon.seller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Satıcı tablosuna erişim. Kayıt kimliği kullanıcı kimliğiyle aynı olduğu için
 * "kullanıcının başvurusu" doğrudan findById(userId) ile bulunur.
 */
public interface SellerRepository extends JpaRepository<Seller, UUID> {

    /**
     * Admin'in başvuru listesi: bir durumdaki başvurular, isteğe bağlı aramayla. Arama mağaza adında,
     * başvuranın adında ve e-postasında, büyük-küçük harfe bakmadan yapılır. Sıralama Pageable'dan gelir.
     */
    @Query("""
            select s from Seller s
            where s.status = :status
              and (:anyText = true
                   or lower(s.storeName) like :pattern
                   or lower(coalesce(s.applicantName, '')) like :pattern
                   or lower(coalesce(s.applicantEmail, '')) like :pattern)
            """)
    Page<Seller> searchByStatus(@Param("status") SellerStatus status, @Param("anyText") boolean anyText,
                                @Param("pattern") String pattern, Pageable pageable);

    long countByStatus(SellerStatus status);

    List<Seller> findAllByStatusOrderByStoreNameAsc(SellerStatus status);

    /** Mağaza adı başka bir kullanıcıda var mı (büyük/küçük harf farkı gözetmez). */
    boolean existsByStoreNameIgnoreCaseAndIdNot(String storeName, UUID id);

    boolean existsBySlugAndIdNot(String slug, UUID id);

    Optional<Seller> findBySlugAndStatus(String slug, SellerStatus status);
}
