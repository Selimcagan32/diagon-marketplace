package com.selimcagan.diagon.order;

import com.selimcagan.diagon.catalog.CatalogApi;
import com.selimcagan.diagon.catalog.ProductSummaryResponse;
import com.selimcagan.diagon.seller.SellerApi;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Yönetim panelinin genel bakışı. Ciro ve siparişler bu modülde; satıcı ve ürün sayıları
 * ilgili modüllerin API'lerinden okunur (başka modülün tablosuna sorgu atılmaz).
 */
@Service
public class AdminOverviewService {

    /** Ödenmiş sayılan durumlar: ödeme alınmış ve iptal edilmemiş sipariş. */
    static final Set<OrderStatus> PAID_STATUSES =
            EnumSet.of(OrderStatus.PAID, OrderStatus.PREPARING, OrderStatus.SHIPPED, OrderStatus.DELIVERED);

    private static final int BEST_SELLERS = 5;

    private final OrderRepository orderRepository;
    private final SubOrderRepository subOrderRepository;
    private final SellerApi sellerApi;
    private final CatalogApi catalogApi;

    public AdminOverviewService(OrderRepository orderRepository, SubOrderRepository subOrderRepository,
                                SellerApi sellerApi, CatalogApi catalogApi) {
        this.orderRepository = orderRepository;
        this.subOrderRepository = subOrderRepository;
        this.sellerApi = sellerApi;
        this.catalogApi = catalogApi;
    }

    @Transactional(readOnly = true)
    public AdminOverviewResponse overview() {
        OrderRepository.OrderTotals totals = orderRepository.sumByStatusIn(PAID_STATUSES);
        List<OrderSummaryResponse> recent = orderRepository.findTop5ByOrderByCreatedAtDesc().stream()
                .map(OrderSummaryResponse::from)
                .toList();
        return new AdminOverviewResponse(
                totals.getTotal(),
                subOrderRepository.sumCommissionByStatusIn(PAID_STATUSES),
                totals.getCount(),
                sellerApi.countApproved(),
                catalogApi.countActiveProducts(),
                recent,
                bestSellers());
    }

    // Satış adetleri siparişten, ad ve görsel katalogdan; satıştan kaldırılmış ürün listede yer almaz.
    private List<AdminOverviewResponse.BestSeller> bestSellers() {
        List<SubOrderRepository.ProductSales> sales = subOrderRepository.findBestSellingProducts(BEST_SELLERS);
        Map<UUID, ProductSummaryResponse> cards = catalogApi
                .findActiveSummaries(sales.stream().map(SubOrderRepository.ProductSales::getProductId).toList())
                .stream()
                .collect(Collectors.toMap(ProductSummaryResponse::id, Function.identity()));
        return sales.stream()
                .filter(sale -> cards.containsKey(sale.getProductId()))
                .map(sale -> {
                    ProductSummaryResponse card = cards.get(sale.getProductId());
                    return new AdminOverviewResponse.BestSeller(card.id(), card.name(), card.imageUrl(),
                            sale.getQuantity());
                })
                .toList();
    }
}
