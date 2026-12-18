package com.selimcagan.diagon.catalog;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Örnek veride hiçbir alt kategori boş görünmesin: her alt kategoride en az beş aktif ürün olmalı. */
@SpringBootTest
class CategoryProductCountDataTest {

    private static final int MIN_PRODUCTS = 5;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void everySubcategoryHasEnoughProducts() {
        // Ürün, ek kategorisinde de listelendiği için ek kategoriler de sayılır.
        List<String> sparse = jdbc.queryForList("""
                select c.slug from catalog.categories c
                where c.parent_id is not null
                  and (select count(*) from catalog.products p
                       where p.active and (p.category_id = c.id or exists (
                           select 1 from catalog.product_extra_categories e
                           where e.product_id = p.id and e.category_id = c.id))) < ?
                """, String.class, MIN_PRODUCTS);

        assertThat(sparse).isEmpty();
    }
}
