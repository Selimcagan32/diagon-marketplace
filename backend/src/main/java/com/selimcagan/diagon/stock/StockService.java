package com.selimcagan.diagon.stock;

import com.selimcagan.diagon.common.exception.BusinessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Stok iş kuralları. StockApi'nin tek uygulamasıdır; diğer modüller bu sınıfı
 * doğrudan değil StockApi üzerinden çağırır.
 */
@Service
public class StockService implements StockApi {

    private final StockRepository stockRepository;

    public StockService(StockRepository stockRepository) {
        this.stockRepository = stockRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public StockLevel getLevel(UUID variantId) {
        return stockRepository.findById(variantId)
                .map(StockLevel::from)
                .orElseGet(() -> StockLevel.empty(variantId));
    }

    @Override
    @Transactional
    public StockLevel setQuantity(UUID variantId, int quantity) {
        Stock stock = stockRepository.findById(variantId)
                .map(existing -> {
                    existing.changeQuantity(quantity);
                    return existing;
                })
                .orElseGet(() -> new Stock(variantId, quantity));
        try {
            return StockLevel.from(stockRepository.saveAndFlush(stock));
        } catch (DataIntegrityViolationException ex) {
            // Aynı varyant için ilk stok kaydını aynı anda iki istek açmaya çalıştı.
            throw new BusinessException("STOCK_CONCURRENT_UPDATE", "Stok aynı anda güncellendi, tekrar deneyin");
        }
    }
}
