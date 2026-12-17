package com.selimcagan.diagon.catalog;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Satıcı panelindeki ürün tablosu. Örnek veri Mavi mağazası; stoklar V32'den gelir. */
@SpringBootTest
@Transactional
class SellerProductListTest {

    private static final UUID MAVI = UUID.fromString("caecfcf3-6eb0-5cbb-981e-182c4924c7da");

    @Autowired
    private ProductService productService;

    @Test
    void rowsCarryPriceRangeAndTotalStock() {
        List<SellerProductRow> rows = productService.listOwn(MAVI);

        assertThat(rows).hasSize(22);
        SellerProductRow jean = rows.stream()
                .filter(row -> row.name().equals("Mavi Star Jean Pantolon"))
                .findFirst().orElseThrow();
        assertThat(jean.variantCount()).isEqualTo(3);
        assertThat(jean.skus()).contains("MAVI-STAR-JEAN-PANTOLON-1");
        assertThat(jean.minPrice()).isEqualByComparingTo("1019.99");
        assertThat(jean.maxPrice()).isEqualByComparingTo("1019.99");
        // 36 beden tükendi (0), 38 bedenden 3, 40 bedenden 20 kaldı.
        assertThat(jean.available()).isEqualTo(23);
        assertThat(jean.soldOutVariants()).isEqualTo(1);
    }

    @Test
    void sellerWithoutProductsGetsEmptyList() {
        assertThat(productService.listOwn(UUID.randomUUID())).isEmpty();
    }
}
