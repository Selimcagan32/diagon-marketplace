package com.selimcagan.diagon.catalog;

import java.util.UUID;

/**
 * Tek kategorinin bilgisi (admin işlemlerinin cevabı).
 */
public record CategoryResponse(UUID id, UUID parentId, String name, String slug, int sortOrder) {

    public static CategoryResponse from(Category category) {
        return new CategoryResponse(category.getId(), category.getParentId(),
                category.getName(), category.getSlug(), category.getSortOrder());
    }
}
