package com.selimcagan.diagon.stock;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/**
 * Stok tablosuna erişim. Kayıt kimliği varyant kimliğidir.
 */
public interface StockRepository extends JpaRepository<Stock, UUID> {
}
