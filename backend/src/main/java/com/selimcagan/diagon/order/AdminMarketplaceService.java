package com.selimcagan.diagon.order;

import com.selimcagan.diagon.catalog.CatalogApi;
import com.selimcagan.diagon.common.api.PageResponse;
import com.selimcagan.diagon.seller.SellerApi;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Yönetim panelinin mağaza ve sipariş listeleri. Mağaza listesi üç modülü birleştirir: mağaza bilgisi
 * satıcı modülünden, ürün sayısı katalogdan, ciro bu modüldeki alt siparişlerden gelir.
 */
@Service
public class AdminMarketplaceService {

    private static final int MAX_PAGE_SIZE = 50;

    private final SubOrderRepository subOrderRepository;
    private final OrderRepository orderRepository;
    private final SellerApi sellerApi;
    private final CatalogApi catalogApi;

    public AdminMarketplaceService(SubOrderRepository subOrderRepository, OrderRepository orderRepository,
                                   SellerApi sellerApi, CatalogApi catalogApi) {
        this.subOrderRepository = subOrderRepository;
        this.orderRepository = orderRepository;
        this.sellerApi = sellerApi;
        this.catalogApi = catalogApi;
    }

    /** Onaylı mağazalar, cirosu yüksekten düşüğe; cirosu eşit olanlar ada göre. */
    @Transactional(readOnly = true)
    public List<AdminStoreResponse> stores() {
        Map<UUID, Long> products = catalogApi.countActiveProductsBySeller();
        Map<UUID, SubOrderRepository.SellerSales> sales =
                subOrderRepository.sumBySellerAndStatusIn(AdminOverviewService.PAID_STATUSES).stream()
                        .collect(Collectors.toMap(SubOrderRepository.SellerSales::getSellerId, Function.identity()));
        return sellerApi.findApprovedStores().stream()
                .map(store -> {
                    SubOrderRepository.SellerSales sale = sales.get(store.id());
                    return new AdminStoreResponse(store.id(), store.storeName(), store.slug(), store.official(),
                            store.city(), store.joinedAt(), products.getOrDefault(store.id(), 0L),
                            sale == null ? 0 : sale.getOrders(), sale == null ? BigDecimal.ZERO : sale.getRevenue());
                })
                .sorted(Comparator.comparing(AdminStoreResponse::revenue).reversed())
                .toList();
    }

    /**
     * Bütün siparişler, en yeniden eskiye; durum verilirse sadece o durumdakiler.
     * Sayfa numarası negatifse 0, sayfa boyutu 1 ile 50 arasına çekilir.
     */
    @Transactional(readOnly = true)
    public PageResponse<AdminOrderResponse> orders(OrderStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Page<Order> orders = status == null
                ? orderRepository.findAll(pageable)
                : orderRepository.findByStatus(status, pageable);
        return PageResponse.from(orders.map(AdminOrderResponse::from));
    }
}
