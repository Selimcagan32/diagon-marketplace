package com.selimcagan.diagon.stock;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

/** Örnek veride sitedeki bütün stok halleri görünsün: azalan ve tükenen varyantlar da olmalı. */
@SpringBootTest
class SampleStockDataTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void sampleDataHasLowAndSoldOutVariants() {
        Integer low = jdbc.queryForObject(
                "select count(*) from stock.stocks where quantity - reserved between 1 and 5", Integer.class);
        Integer soldOut = jdbc.queryForObject(
                "select count(*) from stock.stocks where quantity - reserved <= 0", Integer.class);

        assertThat(low).isGreaterThanOrEqualTo(10);
        assertThat(soldOut).isGreaterThanOrEqualTo(5);
    }
}
