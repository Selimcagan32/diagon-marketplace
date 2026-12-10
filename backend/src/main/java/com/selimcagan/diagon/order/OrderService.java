package com.selimcagan.diagon.order;

import com.selimcagan.diagon.common.api.PageResponse;
import com.selimcagan.diagon.common.exception.NotFoundException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Sipariş iş kuralları. Müşteri sadece kendi siparişlerini görür.
 */
@Service
public class OrderService {

    static final int MAX_PAGE_SIZE = 50;

    private final OrderRepository orderRepository;

    public OrderService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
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
}
