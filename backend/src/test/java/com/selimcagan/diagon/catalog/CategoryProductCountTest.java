package com.selimcagan.diagon.catalog;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Yönetim panelindeki kategori ürün sayıları, silme kuralının baktığı ürünlerle aynı olmalı. */
@SpringBootTest
@Transactional
class CategoryProductCountTest {

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void countsMainAndExtraCategoryProductsOnce() {
        // Ana kategorisi ek kategorisiyle aynı olan ürün bir kez sayılmalı.
        UUID product = jdbc.queryForObject("select id from catalog.products limit 1", UUID.class);
        UUID category = jdbc.queryForObject("select category_id from catalog.products where id = ?", UUID.class,
                product);
        jdbc.update("insert into catalog.product_extra_categories (product_id, category_id) values (?, ?)",
                product, category);

        assertThat(categoryService.productCounts()).isEqualTo(expectedCounts());
    }

    /** Her kategori için, ana ya da ek kategorisi o olan ürünler; sorgu servisinkinden farklı yazıldı. */
    private Map<UUID, Long> expectedCounts() {
        Map<UUID, Long> counts = new HashMap<>();
        jdbc.query("""
                select c.id, count(p.id) from catalog.categories c
                join catalog.products p on p.category_id = c.id
                    or exists (select 1 from catalog.product_extra_categories e
                               where e.product_id = p.id and e.category_id = c.id)
                group by c.id
                """, row -> {
            counts.put(row.getObject(1, UUID.class), row.getLong(2));
        });
        return counts;
    }
}
