package com.selimcagan.diagon.catalog;

import com.selimcagan.diagon.common.config.CacheNames;
import com.selimcagan.diagon.common.exception.BusinessException;
import com.selimcagan.diagon.common.exception.NotFoundException;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Kategori ağacı: herkese açık okuma, admin için ekleme, güncelleme ve silme.
 */
@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;

    public CategoryService(CategoryRepository categoryRepository, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.productRepository = productRepository;
    }

    /**
     * Bütün kategoriler tek sorguda okunur, üst kategoriye göre gruplanır ve
     * köklerden başlayarak iç içe ağaç kurulur. Ağaç her sayfada istendiği için Redis'te önbelleğe alınır.
     */
    @Cacheable(cacheNames = CacheNames.CATEGORY_TREE, key = "'all'")
    @Transactional(readOnly = true)
    public List<CategoryTreeResponse> tree() {
        Map<UUID, List<Category>> childrenByParent = new HashMap<>();
        for (Category category : categoryRepository.findAllByOrderBySortOrderAscNameAsc()) {
            // Kök kategorilerin anahtarı null; HashMap null anahtarı kabul eder.
            childrenByParent.computeIfAbsent(category.getParentId(), key -> new ArrayList<>()).add(category);
        }
        return buildLevel(null, childrenByParent);
    }

    private List<CategoryTreeResponse> buildLevel(UUID parentId, Map<UUID, List<Category>> childrenByParent) {
        return childrenByParent.getOrDefault(parentId, List.of()).stream()
                .map(category -> new CategoryTreeResponse(
                        category.getId(),
                        category.getName(),
                        category.getSlug(),
                        category.getSortOrder(),
                        buildLevel(category.getId(), childrenByParent)))
                .toList();
    }

    /** Kategori başına ürün sayısı, yönetim paneli için; ürünü olmayan kategori sonuçta yer almaz. */
    @Transactional(readOnly = true)
    public Map<UUID, Long> productCounts() {
        return productRepository.countByCategory().stream()
                .collect(Collectors.toMap(ProductRepository.CategoryProductCount::getCategoryId,
                        ProductRepository.CategoryProductCount::getCount));
    }

    @CacheEvict(cacheNames = CacheNames.CATEGORY_TREE, allEntries = true)
    @Transactional
    public CategoryResponse create(CategoryRequest request) {
        requireParentExists(request.parentId());
        if (categoryRepository.existsBySlug(request.slug())) {
            throw slugTaken();
        }
        Category category = new Category(request.parentId(), request.name(), request.slug(), request.sortOrder());
        return CategoryResponse.from(saveAndFlush(category));
    }

    @CacheEvict(cacheNames = CacheNames.CATEGORY_TREE, allEntries = true)
    @Transactional
    public CategoryResponse update(UUID categoryId, CategoryRequest request) {
        Category category = find(categoryId);
        requireParentExists(request.parentId());
        requireNoCycle(categoryId, request.parentId());
        if (categoryRepository.existsBySlugAndIdNot(request.slug(), categoryId)) {
            throw slugTaken();
        }
        category.update(request.parentId(), request.name(), request.slug(), request.sortOrder());
        return CategoryResponse.from(saveAndFlush(category));
    }

    /** Alt kategorisi ya da ürünü olan kategori silinemez; önce onlar taşınmalı. */
    @CacheEvict(cacheNames = CacheNames.CATEGORY_TREE, allEntries = true)
    @Transactional
    public void delete(UUID categoryId) {
        Category category = find(categoryId);
        if (categoryRepository.existsByParentId(categoryId)) {
            throw new BusinessException("CATEGORY_HAS_CHILDREN", "Alt kategorisi olan kategori silinemez");
        }
        if (productRepository.existsByCategoryId(categoryId)) {
            throw new BusinessException("CATEGORY_HAS_PRODUCTS", "Ürünü olan kategori silinemez");
        }
        categoryRepository.delete(category);
    }

    /** Ürün modülü içinden çağrılır: ürün sadece var olan bir kategoriye bağlanabilir. */
    @Transactional(readOnly = true)
    public void requireExists(UUID categoryId) {
        if (!categoryRepository.existsById(categoryId)) {
            throw new NotFoundException("Kategori bulunamadı");
        }
    }

    /**
     * Ürün sadece en alttaki kategoriye eklenir: "Elektronik" değil "Elektronik › Telefon".
     * Üst kategori sayfası alt kategorilerin ürünlerini zaten gösterir.
     */
    public void requireLeaf(UUID categoryId) {
        requireExists(categoryId);
        if (categoryRepository.existsByParentId(categoryId)) {
            throw new BusinessException("CATEGORY_NOT_LEAF", "Ürün için bir alt kategori seçin");
        }
    }

    /**
     * Verilen kategorilerin ve üst kategorilerinin adları, tekrarsız: [Roman, Kitap].
     * Arama indeksi bu adları tutar; "kitap" araması alt kategorideki ürünleri de bulur.
     * Bilinmeyen kimlik atlanır.
     */
    @Transactional(readOnly = true)
    public List<String> namesWithAncestors(Collection<UUID> categoryIds) {
        Map<UUID, Category> byId = new HashMap<>();
        for (Category category : categoryRepository.findAll()) {
            byId.put(category.getId(), category);
        }
        Set<String> names = new LinkedHashSet<>();
        for (UUID id : categoryIds) {
            for (Category current = byId.get(id); current != null; current = byId.get(current.getParentId())) {
                names.add(current.getName());
            }
        }
        return List.copyOf(names);
    }

    /**
     * Kategori filtresi için: verilen kategori ve bütün alt kategorileri.
     * "Kitap" seçilince "Roman" altındaki ürünler de listelenir.
     * Kategoriler tek sorguda okunur, ağaç bellekte aşağı doğru taranır.
     */
    @Transactional(readOnly = true)
    public Set<UUID> withDescendants(UUID categoryId) {
        requireExists(categoryId);
        Map<UUID, List<UUID>> childIdsByParent = new HashMap<>();
        for (Category category : categoryRepository.findAll()) {
            if (category.getParentId() != null) {
                childIdsByParent.computeIfAbsent(category.getParentId(), key -> new ArrayList<>())
                        .add(category.getId());
            }
        }
        Set<UUID> result = new HashSet<>();
        Deque<UUID> toVisit = new ArrayDeque<>();
        toVisit.add(categoryId);
        while (!toVisit.isEmpty()) {
            UUID current = toVisit.poll();
            result.add(current);
            toVisit.addAll(childIdsByParent.getOrDefault(current, List.of()));
        }
        return result;
    }

    private void requireParentExists(UUID parentId) {
        if (parentId != null && !categoryRepository.existsById(parentId)) {
            throw new NotFoundException("Üst kategori bulunamadı");
        }
    }

    /**
     * Bir kategori kendi altına taşınamaz. Yeni üst kategoriden köke doğru yürünür;
     * yolda kategorinin kendisine rastlanırsa ağaç döngüye girerdi.
     */
    private void requireNoCycle(UUID categoryId, UUID newParentId) {
        UUID current = newParentId;
        while (current != null) {
            if (current.equals(categoryId)) {
                throw new BusinessException("CATEGORY_CYCLE", "Kategori kendi altına taşınamaz");
            }
            current = find(current).getParentId();
        }
    }

    private Category find(UUID categoryId) {
        return categoryRepository.findById(categoryId)
                .orElseThrow(() -> new NotFoundException("Kategori bulunamadı"));
    }

    private Category saveAndFlush(Category category) {
        try {
            return categoryRepository.saveAndFlush(category);
        } catch (DataIntegrityViolationException ex) {
            // Kontrolden sonra aynı anda gelen başka bir istek aynı slug'ı yazdı.
            throw slugTaken();
        }
    }

    private static BusinessException slugTaken() {
        return new BusinessException("CATEGORY_SLUG_TAKEN", "Bu slug başka bir kategoride kullanılıyor");
    }
}
