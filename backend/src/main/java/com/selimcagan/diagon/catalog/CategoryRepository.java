package com.selimcagan.diagon.catalog;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

/**
 * Kategori tablosuna erişim. Kategori sayısı az olduğu için ağaç tek sorguyla okunup bellekte kurulur.
 */
public interface CategoryRepository extends JpaRepository<Category, UUID> {

    List<Category> findAllByOrderBySortOrderAscNameAsc();

    boolean existsByParentId(UUID parentId);

    boolean existsBySlugAndIdNot(String slug, UUID id);

    boolean existsBySlug(String slug);
}
