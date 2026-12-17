package com.selimcagan.diagon.catalog;

import com.selimcagan.diagon.seller.SellerApi;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Ürün kartlarına mağaza adını ekler. Mağaza adları satıcı modülündedir; bir sayfadaki bütün satıcılar
 * tek sorguyla okunur (kart başına ayrı sorgu atılmaz).
 */
@Component
class StoreNames {

    private final SellerApi sellerApi;

    StoreNames(SellerApi sellerApi) {
        this.sellerApi = sellerApi;
    }

    List<ProductSummaryResponse> fill(List<ProductSummaryResponse> products) {
        if (products.isEmpty()) {
            return products;
        }
        Map<UUID, String> names = sellerApi.findStoreNames(products.stream()
                .map(ProductSummaryResponse::sellerId)
                .collect(Collectors.toSet()));
        return products.stream()
                .map(product -> product.withStoreName(names.get(product.sellerId())))
                .toList();
    }
}
