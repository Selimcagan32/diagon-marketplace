package com.selimcagan.diagon.order;

import com.selimcagan.diagon.cart.CartApi;
import com.selimcagan.diagon.catalog.CatalogApi;
import com.selimcagan.diagon.catalog.VariantInfo;
import com.selimcagan.diagon.common.api.PageResponse;
import com.selimcagan.diagon.common.exception.BusinessException;
import com.selimcagan.diagon.common.exception.NotFoundException;
import com.selimcagan.diagon.identity.AddressApi;
import com.selimcagan.diagon.identity.AddressInfo;
import com.selimcagan.diagon.seller.SellerApi;
import com.selimcagan.diagon.stock.StockApi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Sipariş iş kuralları. Müşteri sadece kendi siparişlerini görür.
 *
 * Sipariş kullanıcının sepetinden oluşur: kalemler satıcılara göre alt siparişlere bölünür,
 * sipariş kaydı ve stok rezervasyonu tek transaction'da yazılır. Stok yetmezse rezervasyon
 * hata fırlatır ve sipariş de geri alınır; yarım kalmış sipariş oluşmaz.
 */
@Service
@EnableConfigurationProperties(OrderProperties.class)
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    static final int MAX_PAGE_SIZE = 50;

    private final OrderRepository orderRepository;
    private final CartApi cartApi;
    private final CatalogApi catalogApi;
    private final StockApi stockApi;
    private final AddressApi addressApi;
    private final SellerApi sellerApi;
    private final OrderProperties properties;

    public OrderService(OrderRepository orderRepository, CartApi cartApi, CatalogApi catalogApi,
                        StockApi stockApi, AddressApi addressApi, SellerApi sellerApi,
                        OrderProperties properties) {
        this.orderRepository = orderRepository;
        this.cartApi = cartApi;
        this.catalogApi = catalogApi;
        this.stockApi = stockApi;
        this.addressApi = addressApi;
        this.sellerApi = sellerApi;
        this.properties = properties;
    }

    /**
     * Kullanıcının sepetinden sipariş oluşturur.
     * Sepet boşsa, sepette satıştan kalkmış ürün varsa ya da stok yetmezse sipariş oluşmaz (409).
     */
    @Transactional
    public OrderResponse create(UUID customerId, OrderCreateRequest request) {
        Map<UUID, Integer> cartItems = cartApi.getUserCartItems(customerId);
        if (cartItems.isEmpty()) {
            throw new BusinessException("CART_EMPTY", "Sepetiniz boş");
        }
        AddressInfo address = addressApi.getOwnedAddress(customerId, request.addressId());

        Map<UUID, VariantInfo> variants = catalogApi.findPurchasableVariants(cartItems.keySet());
        if (variants.size() != cartItems.size()) {
            throw new BusinessException("CART_ITEM_UNAVAILABLE",
                    "Sepetinizdeki bazı ürünler artık satışta değil, sepetinizi kontrol edin");
        }

        Order order = new Order(customerId, new ShippingAddress(address.recipientName(), address.phone(),
                address.city(), address.district(), address.addressLine(), address.postalCode()));
        splitBySeller(order, variants.values(), cartItems);
        orderRepository.save(order);

        // Aynı transaction: stok yetmezse BusinessException fırlar, yukarıdaki sipariş kaydı da geri alınır.
        stockApi.reserve(order.getId(), cartItems);

        clearCartAfterCommit(customerId);
        return OrderResponse.from(order);
    }

    /** Müşterinin siparişleri, en yeniden eskiye. */
    @Transactional(readOnly = true)
    public PageResponse<OrderSummaryResponse> listMine(UUID customerId, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        return PageResponse.from(orderRepository.findByCustomerId(customerId, pageable)
                .map(OrderSummaryResponse::from));
    }

    /** Müşterinin tek siparişi; başkasının siparişi 404 döner. */
    @Transactional(readOnly = true)
    public OrderResponse getMine(UUID customerId, UUID orderId) {
        return orderRepository.findByIdAndCustomerId(orderId, customerId)
                .map(OrderResponse::from)
                .orElseThrow(() -> new NotFoundException("Sipariş bulunamadı"));
    }

    /** Her satıcı için bir alt sipariş açar; alt siparişler mağaza adına, kalemler ürün adına göre sıralanır. */
    private void splitBySeller(Order order, Collection<VariantInfo> variants, Map<UUID, Integer> quantities) {
        Map<UUID, List<VariantInfo>> bySeller = variants.stream()
                .collect(Collectors.groupingBy(VariantInfo::sellerId));
        Map<UUID, String> storeNames = sellerApi.findStoreNames(bySeller.keySet());

        bySeller.keySet().stream()
                .sorted(Comparator.comparing(sellerId -> storeName(storeNames, sellerId)))
                .forEach(sellerId -> {
                    SubOrder subOrder = order.addSubOrder(sellerId, storeName(storeNames, sellerId),
                            properties.commissionRate());
                    bySeller.get(sellerId).stream()
                            .sorted(Comparator.comparing(VariantInfo::productName))
                            .forEach(v -> subOrder.addItem(v.variantId(), v.productId(), v.productName(),
                                    v.variantName(), v.imageUrl(), v.price(), quantities.get(v.variantId())));
                });
    }

    private static String storeName(Map<UUID, String> storeNames, UUID sellerId) {
        String name = storeNames.get(sellerId);
        if (name == null) {
            throw new IllegalStateException("Ürünün satıcısı bulunamadı: " + sellerId);
        }
        return name;
    }

    /**
     * Sepet Redis'tedir ve veritabanı transaction'ına katılmaz. Sipariş geri alınırsa sepet
     * kaybolmasın diye sepet sadece commit başarılı olduktan sonra silinir.
     */
    private void clearCartAfterCommit(UUID customerId) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    cartApi.clearUserCart(customerId);
                } catch (RuntimeException ex) {
                    // Sipariş oluştu; sepetin silinememesi siparişi bozmaz, sadece loglanır.
                    log.warn("Sipariş sonrası sepet silinemedi: kullanıcı {}", customerId, ex);
                }
            }
        });
    }
}
