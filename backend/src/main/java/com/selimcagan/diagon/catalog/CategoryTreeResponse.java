package com.selimcagan.diagon.catalog;

import java.util.List;
import java.util.UUID;

/**
 * Kategori ağacının bir düğümü; alt kategoriler children içinde iç içe gelir.
 */
public record CategoryTreeResponse(UUID id, String name, String slug, List<CategoryTreeResponse> children) {
}
