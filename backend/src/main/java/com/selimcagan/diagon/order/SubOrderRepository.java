package com.selimcagan.diagon.order;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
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

    /** Verilen durumlardaki alt siparişlerden kesilen toplam komisyon (pazar yerinin geliri). */
    @Query("select coalesce(sum(s.commissionAmount), 0) from SubOrder s where s.status in :statuses")
    BigDecimal sumCommissionByStatusIn(@Param("statuses") Collection<OrderStatus> statuses);

    /** En çok satan ürünler ve satılan adetleri; sayım ve sıra {@link #findBestSellingProductIds} ile aynı. */
    @Query(value = """
            select oi.product_id as productId, sum(oi.quantity) as quantity
            from orders.order_items oi
            join orders.sub_orders so on so.id = oi.sub_order_id
            where so.status in ('PAID', 'PREPARING', 'SHIPPED', 'DELIVERED')
            group by oi.product_id
            order by sum(oi.quantity) desc, count(distinct so.order_id) desc, oi.product_id
            limit :limit
            """, nativeQuery = true)
    List<ProductSales> findBestSellingProducts(@Param("limit") int limit);

    /** Satıcı başına ödenmiş alt sipariş sayısı ve tutarı (satıcının cirosu). */
    @Query("""
            select s.sellerId as sellerId, count(s) as orders, sum(s.subtotal) as revenue
            from SubOrder s where s.status in :statuses group by s.sellerId
            """)
    List<SellerSales> sumBySellerAndStatusIn(@Param("statuses") Collection<OrderStatus> statuses);

    long countBySellerIdAndStatus(UUID sellerId, OrderStatus status);

    /** Satıcının verilen andan beri verilen durumlardaki alt siparişleri: adet, tutar ve satıcıya kalan. */
    @Query("""
            select count(s) as orders, coalesce(sum(s.subtotal), 0) as sales, coalesce(sum(s.sellerPayout), 0) as payout
            from SubOrder s
            where s.sellerId = :sellerId and s.status in :statuses and s.createdAt >= :since
            """)
    SellerTotals sumBySellerSince(@Param("sellerId") UUID sellerId,
                                  @Param("statuses") Collection<OrderStatus> statuses,
                                  @Param("since") Instant since);

    interface SellerTotals {
        long getOrders();

        BigDecimal getSales();

        BigDecimal getPayout();
    }

    interface SellerSales {
        UUID getSellerId();

        long getOrders();

        BigDecimal getRevenue();
    }

    interface ProductSales {
        UUID getProductId();

        long getQuantity();
    }
}
