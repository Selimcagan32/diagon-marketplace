package com.selimcagan.diagon.catalog;

/**
 * Marka süzgecindeki bir satır: marka ve o markanın kaç aktif ürünü olduğu.
 */
public record BrandCountResponse(String name, long count) {
}
