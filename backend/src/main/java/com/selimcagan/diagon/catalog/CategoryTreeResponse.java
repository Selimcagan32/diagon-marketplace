package com.selimcagan.diagon.catalog;

import java.util.List;
import java.util.UUID;

/**
 * Kategori ağacının bir düğümü; alt kategoriler children içinde iç içe gelir.
 * sortOrder, admin panelinin kategoriyi düzenlerken mevcut sırayı göstermesi içindir.
 */
public record CategoryTreeResponse(UUID id, String name, String slug, int sortOrder,
                                   List<CategoryTreeResponse> children) {
}
