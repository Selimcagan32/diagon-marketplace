package com.selimcagan.diagon.catalog;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Örnek veride her aktif ürünün en az üç cümlelik açıklaması ve en az beş özelliği olmalı. */
@SpringBootTest
class ProductDescriptionDataTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void everyActiveProductHasDetailedDescription() {
        List<String> tooShort = jdbc.queryForList("""
                select p.name from catalog.products p
                where p.active
                  and coalesce(array_length(regexp_split_to_array(trim(p.description), '[.!?](\\s|$)'), 1) - 1, 0) < 3
                """, String.class);

        assertThat(tooShort).isEmpty();
    }

    @Test
    void everyActiveProductHasAtLeastFiveAttributes() {
        List<String> fewAttributes = jdbc.queryForList("""
                select p.name from catalog.products p
                where p.active and (select count(*) from jsonb_object_keys(p.attributes)) < 5
                """, String.class);

        assertThat(fewAttributes).isEmpty();
    }
}
