package com.selimcagan.diagon.order;

import com.selimcagan.diagon.catalog.CatalogApi;
import com.selimcagan.diagon.catalog.ProductSummaryResponse;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Listenin kuralları (en az 4, en fazla 8 ürün, satış sırası) Spring olmadan denenir;
 * sorgu ve katalog taklit edilir. Sorgunun kendisi BestSellerQueryTest'te.
 */
class BestSellerServiceTest {

    private final SubOrderRepository subOrderRepository = mock(SubOrderRepository.class);
    private final CatalogApi catalogApi = mock(CatalogApi.class);
    private final BestSellerService service = new BestSellerService(subOrderRepository, catalogApi);

    @Test
    void returnsAtMostTwelveInSalesOrder() {
        List<UUID> ids = ids(16);
        when(subOrderRepository.findBestSellingProductIds(anyInt())).thenReturn(ids);
        when(catalogApi.findActiveSummaries(ids)).thenReturn(summaries(ids));

        List<ProductSummaryResponse> result = service.bestSellers();

        assertThat(result).extracting(ProductSummaryResponse::id).containsExactlyElementsOf(ids.subList(0, 12));
    }

    @Test
    void fewerThanFourActiveProductsMeansNoSection() {
        List<UUID> ids = ids(5);
        when(subOrderRepository.findBestSellingProductIds(anyInt())).thenReturn(ids);
        // İkisi satıştan kaldırılmış; katalog sadece 3 aktif ürün döner.
        when(catalogApi.findActiveSummaries(ids)).thenReturn(summaries(ids.subList(0, 3)));

        assertThat(service.bestSellers()).isEmpty();
    }

    @Test
    void exactlyFourIsEnough() {
        List<UUID> ids = ids(4);
        when(subOrderRepository.findBestSellingProductIds(anyInt())).thenReturn(ids);
        when(catalogApi.findActiveSummaries(ids)).thenReturn(summaries(ids));

        assertThat(service.bestSellers()).hasSize(4);
    }

    private static List<UUID> ids(int count) {
        return IntStream.range(0, count).mapToObj(i -> UUID.randomUUID()).toList();
    }

    private static List<ProductSummaryResponse> summaries(List<UUID> ids) {
        return ids.stream()
                .map(id -> new ProductSummaryResponse(id, "Ürün", UUID.randomUUID(), null, BigDecimal.TEN, Instant.now(),
                        null, null, UUID.randomUUID()))
                .toList();
    }
}
