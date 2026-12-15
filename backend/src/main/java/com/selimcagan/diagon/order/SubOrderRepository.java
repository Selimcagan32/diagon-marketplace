package com.selimcagan.diagon.order;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SubOrderRepository extends JpaRepository<SubOrder, UUID> {

    /** Satıcının kendi alt siparişi; başka satıcınınki bulunmaz (404). */
    Optional<SubOrder> findByIdAndSellerId(UUID id, UUID sellerId);

    /**
     * Satıcının verilen durumlardaki alt siparişleri; sıralama Pageable ile verilir.
     * Teslimat adresi ana siparişte olduğu için sipariş de aynı sorguda gelir.
     */
    @EntityGraph(attributePaths = "order")
    Page<SubOrder> findBySellerIdAndStatusIn(UUID sellerId, Collection<OrderStatus> statuses, Pageable pageable);

    /**
     * En çok satan ürünlerin kimlikleri, çoktan aza. Sadece ödenmiş alt siparişler sayılır
     * (PAID ve sonrası); ödenmemiş ya da iptal edilmiş sipariş satış değildir.
     * Satılan adet eşitse daha çok siparişte geçen öne geçer; sonra ürün kimliği, sıra her seferinde aynı olsun.
     */
    @Query(value = """
            select oi.product_id
            from orders.order_items oi
            join orders.sub_orders so on so.id = oi.sub_order_id
            where so.status in ('PAID', 'PREPARING', 'SHIPPED', 'DELIVERED')
            group by oi.product_id
            order by sum(oi.quantity) desc, count(distinct so.order_id) desc, oi.product_id
            limit :limit
            """, nativeQuery = true)
    List<UUID> findBestSellingProductIds(@Param("limit") int limit);
}
