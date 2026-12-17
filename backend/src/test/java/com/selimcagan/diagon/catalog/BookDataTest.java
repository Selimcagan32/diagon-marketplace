package com.selimcagan.diagon.catalog;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Örnek verideki kitaplar: ürün sayfası yazarı ve yayınevini başlığın altında gösterir, ikisi de dolu olmalı. */
@SpringBootTest
class BookDataTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void everyActiveBookHasAuthorAndPublisher() {
        List<String> missing = jdbc.queryForList("""
                select p.name from catalog.products p
                where p.active and p.attributes ->> 'yazar' is not null
                  and coalesce(p.attributes ->> 'yayinevi', '') = ''
                """, String.class);

        assertThat(missing).isEmpty();
    }
}
