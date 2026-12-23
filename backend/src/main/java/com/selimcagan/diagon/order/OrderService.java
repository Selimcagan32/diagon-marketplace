package com.selimcagan.diagon.order;

import com.selimcagan.diagon.cart.CartApi;
import com.selimcagan.diagon.catalog.CatalogApi;
import com.selimcagan.diagon.catalog.VariantInfo;
import com.selimcagan.diagon.common.api.PageResponse;
import com.selimcagan.diagon.common.exception.BusinessException;
import com.selimcagan.diagon.common.exception.NotFoundException;
import com.selimcagan.diagon.common.outbox.OutboxWriter;
import com.selimcagan.diagon.common.outbox.Topics;
import com.selimcagan.diagon.identity.AddressApi;
import com.selimcagan.diagon.identity.AddressInfo;
import com.selimcagan.diagon.seller.SellerApi;
import com.selimcagan.diagon.stock.StockApi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Sipariş iş kuralları. Müşteri sadece kendi siparişlerini görür.
 *
 * Sipariş kullanıcının sepetinden oluşur: kalemler satıcılara göre alt siparişlere bölünür,
 * sipariş kaydı ve stok rezervasyonu tek transaction'da yazılır. Stok yetmezse rezervasyon
 * hata fırlatır ve sipariş de geri alınır; yarım kalmış sipariş oluşmaz.
 *
 * Çift sipariş koruması: istemci her deneme için benzersiz bir idempotency anahtarı gönderir. Aynı anahtar
 * ikinci kez gelirse (çift tıklama, ağ hatasında tekrar) yeni sipariş açılmaz, ilk sipariş döner.
 */
@Service
@EnableConfigurationProperties(OrderProperties.class)
public class OrderService implements OrderApi {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    static final int MAX_PAGE_SIZE = 50;

    /** Satıcının panelinde görünen durumlar: ödeme alınmış, satıcıdan iş bekleyen ya da tamamlanmış. */
    static final List<OrderStatus> SELLER_VISIBLE_STATUSES =
            List.of(OrderStatus.PAID, OrderStatus.PREPARING, OrderStatus.SHIPPED, OrderStatus.DELIVERED);

    /**
     * Ödeme başlarken rezervasyonun en az bu kadar süresi kalmış olmalı. Sağlayıcı çağrısı retry'larla
     * en fazla yaklaşık 11 saniye sürer; bu pay sayesinde para çekilirken rezervasyonun süresi dolmaz
     * ve zaman aşımı görevi ödenmekte olan siparişi iptal etmez.
     */
    static final Duration MIN_TIME_LEFT_TO_PAY = Duration.ofMinutes(1);

    private final OrderRepository orderRepository;
    private final SubOrderRepository subOrderRepository;
    private final CartApi cartApi;
    private final CatalogApi catalogApi;
    private final StockApi stockApi;
    private final AddressApi addressApi;
    private final SellerApi sellerApi;
    private final OrderProperties properties;
    private final OutboxWriter outboxWriter;
    private final OrderMetrics metrics;
    private final TransactionTemplate transactionTemplate;

    public OrderService(OrderRepository orderRepository, SubOrderRepository subOrderRepository, CartApi cartApi,
                        CatalogApi catalogApi, StockApi stockApi, AddressApi addressApi, SellerApi sellerApi,
                        OrderProperties properties, OutboxWriter outboxWriter, OrderMetrics metrics,
                        TransactionTemplate transactionTemplate) {
        this.orderRepository = orderRepository;
        this.subOrderRepository = subOrderRepository;
        this.cartApi = cartApi;
        this.catalogApi = catalogApi;
        this.stockApi = stockApi;
        this.addressApi = addressApi;
        this.sellerApi = sellerApi;
        this.properties = properties;
        this.outboxWriter = outboxWriter;
        this.metrics = metrics;
        this.transactionTemplate = transactionTemplate;
    }

    /**
     * Kullanıcının sepetinden sipariş oluşturur.
     * Sepet boşsa, sepette satıştan kalkmış ürün varsa, stok yetmezse ya da müşterinin ödenmemiş
     * sipariş sayısı sınırdaysa sipariş oluşmaz (409).
     * Anahtar daha önce kullanılmışsa o anahtarla verilen sipariş döner.
     */
    public OrderResponse create(UUID customerId, String idempotencyKey, OrderCreateRequest request) {
        // Önce anahtara bakılır: ilk istek sepeti boşaltmış olsa da tekrar istek siparişi almalı.
        Optional<OrderResponse> existing = findByIdempotencyKey(customerId, idempotencyKey);
        if (existing.isPresent()) {
            return existing.get();
        }
        try {
            return transactionTemplate.execute(status -> createFromCart(customerId, idempotencyKey, request));
        } catch (BusinessException | DataIntegrityViolationException ex) {
            // Aynı anahtarla eşzamanlı başka bir istek siparişi bizden önce oluşturduysa o sipariş döner.
            return findByIdempotencyKey(customerId, idempotencyKey).orElseThrow(() -> ex);
        }
    }

    private Optional<OrderResponse> findByIdempotencyKey(UUID customerId, String idempotencyKey) {
        return transactionTemplate.execute(status ->
                orderRepository.findByCustomerIdAndIdempotencyKey(customerId, idempotencyKey)
                        .map(OrderResponse::from));
    }

    /** Çağıranın transaction'ında çalışır: sipariş, stok rezervasyonu ve olay birlikte yazılır. */
    private OrderResponse createFromCart(UUID customerId, String idempotencyKey, OrderCreateRequest request) {
        requireOpenOrderSlot(customerId);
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

        Order order = new Order(customerId, idempotencyKey, new ShippingAddress(address.recipientName(), address.phone(),
                address.city(), address.district(), address.addressLine(), address.postalCode()));
        splitBySeller(order, variants.values(), cartItems);
        // Hemen yazılır: aynı anahtarlı ikinci istek stok ayırmadan önce benzersizlik kısıtına takılır.
        orderRepository.saveAndFlush(order);

        // Aynı transaction: stok yetmezse BusinessException fırlar, yukarıdaki sipariş kaydı da geri alınır.
        stockApi.reserve(order.getId(), cartItems);

        // Olay da aynı transaction'da outbox'a yazılır; sipariş geri alınırsa olay da geri alınır.
        outboxWriter.append(Topics.ORDER_CREATED, order.getId().toString(), OrderCreatedEvent.from(order));

        clearCartAfterCommit(customerId);
        metrics.countCreatedAfterCommit();
        return OrderResponse.from(order);
    }

    /**
     * Ödenmemiş her sipariş stoğu 15 dakika tutar; sınır, tek hesabın bütün stoğu kilitlemesini önler.
     * Kilit olmadan aynı anda gelen istekler aynı sayıyı görür ve sınırı birlikte aşardı.
     */
    private void requireOpenOrderSlot(UUID customerId) {
        orderRepository.lockCustomer(customerId);
        if (orderRepository.countByCustomerIdAndStatus(customerId, OrderStatus.CREATED) >= properties.maxOpenOrders()) {
            throw new BusinessException("TOO_MANY_OPEN_ORDERS", "En fazla " + properties.maxOpenOrders()
                    + " ödenmemiş siparişiniz olabilir; önce birini ödeyin ya da iptal edin");
        }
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

    /**
     * Ödeme modülü için: siparişi kilitler ve ödemenin sürdüğünü işaretler. Aynı siparişe aynı anda
     * iki ödeme gelirse ikincisi kilidi bekler, işareti görür ve 409 alır; para iki kez çekilmez.
     * Sadece müşterinin kendi CREATED siparişi ödenebilir ve stoğu
     * en az MIN_TIME_LEFT_TO_PAY daha ayrılmış kalmalıdır. Süresi dolmuş ya da dolmak üzere olan
     * sipariş için para çekilmez (409 RESERVATION_EXPIRED); zaman aşımı görevi onu iptal eder.
     */
    @Override
    @Transactional
    public PayableOrder startPayment(UUID customerId, UUID orderId) {
        Order order = orderRepository.findOwnedForUpdate(orderId, customerId)
                .orElseThrow(() -> new NotFoundException("Sipariş bulunamadı"));
        order.startPayment();
        if (!stockApi.isReservedUntil(order.getId(), Instant.now().plus(MIN_TIME_LEFT_TO_PAY))) {
            throw new BusinessException("RESERVATION_EXPIRED",
                    "Siparişin ödeme süresi doldu, ürünleri sepete ekleyip yeniden sipariş verin");
        }
        return new PayableOrder(order.getId(), order.getCustomerId(), order.getTotalAmount());
    }

    /** Ödeme modülü için: ödeme onaylandı, sipariş ödendi ve stok kesinleşti. */
    @Override
    @Transactional
    public void markPaid(UUID orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Sipariş bulunamadı"));
        order.markPaid();
        stockApi.commit(order.getId());
        flushOrConflict();
        outboxWriter.append(Topics.ORDER_PAID, order.getId().toString(), OrderPaidEvent.from(order));
    }

    /** Ödeme modülü için: kart reddedildi, sipariş iptal ve stok serbest. */
    @Override
    @Transactional
    public void cancelUnpaid(UUID orderId) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Sipariş bulunamadı"));
        order.endPayment();
        order.cancel();
        stockApi.release(order.getId());
        flushOrConflict();
        appendCancelled(order, OrderCancelledEvent.Reason.PAYMENT_DECLINED);
    }

    /** Ödeme modülü için: ödeme sonuçsuz bitti, sipariş ödenmeyi beklemeye devam ediyor. */
    @Override
    @Transactional
    public void endPayment(UUID orderId) {
        orderRepository.findById(orderId)
                .orElseThrow(() -> new NotFoundException("Sipariş bulunamadı"))
                .endPayment();
    }

    /**
     * Zaman aşımı görevi için: ödeme süresi dolmuş siparişi iptal eder, ayrılan stok satışa döner.
     * Sipariş bu arada ödendiyse, iptal edildiyse ya da ödemesi sürüyorsa dokunulmaz ve false döner.
     * Ödeme aynı anda siparişi değiştirirse @Version çakışması 409 fırlatır; değişiklik geri alınır.
     */
    @Transactional
    public boolean expireUnpaid(UUID orderId) {
        Order order = orderRepository.findById(orderId).orElse(null);
        if (order == null || order.getStatus() != OrderStatus.CREATED) {
            log.warn("Süresi dolan rezervasyonun siparişi iptal edilemedi: sipariş {}, durum {}",
                    orderId, order == null ? "yok" : order.getStatus());
            return false;
        }
        if (order.isPaymentInProgress()) {
            log.info("Süresi dolan siparişin ödemesi sürüyor, sonuç bekleniyor: {}", orderId);
            return false;
        }
        order.cancel();
        stockApi.release(order.getId());
        flushOrConflict();
        appendCancelled(order, OrderCancelledEvent.Reason.EXPIRED);
        return true;
    }

    /**
     * Müşteri ödenmemiş siparişini iptal eder; ayrılan stok satışa döner.
     * Sipariş durumu ve stok aynı transaction'da değişir. Ödenmiş ya da ödemesi süren sipariş
     * iptal edilemez (409).
     */
    @Transactional
    public OrderResponse cancelMine(UUID customerId, UUID orderId) {
        Order order = orderRepository.findByIdAndCustomerId(orderId, customerId)
                .orElseThrow(() -> new NotFoundException("Sipariş bulunamadı"));
        order.cancel();
        stockApi.release(order.getId());
        flushOrConflict();
        appendCancelled(order, OrderCancelledEvent.Reason.CUSTOMER);
        return OrderResponse.from(order);
    }

    /**
     * Satıcının ödenmiş alt siparişleri, en yeniden eskiye. Ödenmemiş ya da iptal edilmiş alt siparişler
     * satıcıya iş çıkarmadığı için listelenmez. status verilirse sadece o durumdakiler gelir.
     */
    @Transactional(readOnly = true)
    public PageResponse<SellerSubOrderResponse> listSellerSubOrders(UUID sellerId, OrderStatus status,
                                                                    int page, int size) {
        if (status != null && !SELLER_VISIBLE_STATUSES.contains(status)) {
            throw new BusinessException("INVALID_STATUS_FILTER", "Bu durumdaki alt siparişler listelenemez: " + status);
        }
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        Collection<OrderStatus> statuses = status == null ? SELLER_VISIBLE_STATUSES : List.of(status);
        return PageResponse.from(subOrderRepository.findBySellerIdAndStatusIn(sellerId, statuses, pageable)
                .map(SellerSubOrderResponse::from));
    }

    /**
     * Satıcı kendi alt siparişinin durumunu ilerletir; başka satıcının alt siparişi 404 döner.
     *
     * Ana siparişin durumu diğer satıcıların alt siparişlerine de bağlıdır. Önce ana sipariş kilitlenir,
     * alt siparişler kilitten sonra okunur. Kilit olmasaydı aynı anda teslim eden iki satıcı birbirinin
     * değişikliğini göremezdi: ikisi de teslim edilir ama ana sipariş SHIPPED'de kalırdı.
     */
    @Transactional
    public SubOrderResponse advanceSubOrder(UUID sellerId, UUID subOrderId, OrderStatus next) {
        SubOrder subOrder = orderRepository.findBySubOrderForUpdate(subOrderId, sellerId)
                .flatMap(order -> order.findSubOrder(subOrderId))
                .orElseThrow(() -> new NotFoundException("Alt sipariş bulunamadı"));
        subOrder.advanceBySeller(next);
        flushOrConflict();
        return SubOrderResponse.from(subOrder);
    }

    /**
     * Değişiklikler hemen veritabanına yazılır. Aynı siparişi başka bir istek (ödeme, iptal, satıcı)
     * bu arada değiştirdiyse @Version çakışması yakalanır ve 409 döner.
     */
    private void flushOrConflict() {
        try {
            orderRepository.flush();
        } catch (OptimisticLockingFailureException ex) {
            throw new BusinessException("ORDER_CONCURRENT_UPDATE", "Sipariş aynı anda değiştirildi, tekrar deneyin");
        }
    }

    private void appendCancelled(Order order, OrderCancelledEvent.Reason reason) {
        outboxWriter.append(Topics.ORDER_CANCELLED, order.getId().toString(), OrderCancelledEvent.from(order, reason));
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
