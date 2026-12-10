package com.selimcagan.diagon.order;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;

/**
 * Sipariş ayarları; değerler application.yaml'daki "diagon.order" bölümünden gelir.
 *
 * @param commissionRate platformun her alt siparişten aldığı pay (0.10 = yüzde 10); bütün satıcılar için tek oran
 */
@ConfigurationProperties(prefix = "diagon.order")
public record OrderProperties(BigDecimal commissionRate) {

    /** Yanlış oranla uygulama hiç açılmaz. */
    public OrderProperties {
        if (commissionRate == null
                || commissionRate.signum() < 0
                || commissionRate.compareTo(BigDecimal.ONE) >= 0) {
            throw new IllegalArgumentException("diagon.order.commission-rate 0 ile 1 arasında olmalı: " + commissionRate);
        }
    }
}
