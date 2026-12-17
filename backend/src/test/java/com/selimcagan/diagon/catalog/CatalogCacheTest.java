package com.selimcagan.diagon.catalog;

import com.selimcagan.diagon.common.config.CacheNames;
import com.selimcagan.diagon.common.exception.NotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Önbellek gerçek Redis'le denenir. Silme commit'ten sonra yapıldığı için test sınıfı
 * @Transactional değildir; açtığı kategoriyi kendisi siler, ürünü değiştirmeden günceller.
 */
@SpringBootTest
class CatalogCacheTest {

    /** V10 demo ürünü: iPhone 17 Pro Max. */
    private static final UUID SEEDED_PRODUCT = UUID.fromString("411ea8b4-1958-5772-bcb5-21d4ef21cb89");

    @Autowired
    private ProductService productService;

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    private StringRedisTemplate redis;

    @BeforeEach
    void clearCaches() {
        products().clear();
        categoryTree().clear();
    }

    @Test
    void productDetailIsCachedAsJsonWithTtl() {
        ProductResponse fromDatabase = productService.getActive(SEEDED_PRODUCT);
        assertThat(fromDatabase.storeName()).isEqualTo("Apple");
        assertThat(fromDatabase.storeSlug()).isEqualTo("apple");
        assertThat(fromDatabase.storeOfficial()).isTrue();

        assertThat(products().get(SEEDED_PRODUCT, ProductResponse.class)).isEqualTo(fromDatabase);
        String key = "cache:" + CacheNames.PRODUCTS + "::" + SEEDED_PRODUCT;
        assertThat(redis.opsForValue().get(key)).startsWith("{").contains(fromDatabase.name());
        assertThat(redis.getExpire(key)).isPositive();
        assertThat(productService.getActive(SEEDED_PRODUCT)).isEqualTo(fromDatabase);
    }

    @Test
    void missingProductIsNotCached() {
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> productService.getActive(unknown)).isInstanceOf(NotFoundException.class);
        assertThat(products().get(unknown)).isNull();
    }

    @Test
    void productUpdateEvictsCachedDetail() {
        ProductResponse product = productService.getActive(SEEDED_PRODUCT);
        assertThat(products().get(SEEDED_PRODUCT)).isNotNull();

        // Aynı değerlerle güncelleme: veri değişmez, ama önbellek kaydı silinmeli.
        productService.update(product.sellerId(), SEEDED_PRODUCT, new ProductUpdateRequest(
                product.categoryId(), product.name(), product.description(), product.attributes(), product.imageUrl(), true));

        assertThat(products().get(SEEDED_PRODUCT)).isNull();
    }

    @Test
    void categoryChangesEvictCachedTree() {
        List<CategoryTreeResponse> before = categoryService.tree();
        assertThat(categoryTree().get("all")).isNotNull();

        CategoryResponse created = categoryService.create(
                new CategoryRequest(null, "Önbellek Deneme", "onbellek-deneme-" + System.nanoTime(), 99));
        try {
            assertThat(categoryTree().get("all")).isNull();
            assertThat(categoryService.tree()).hasSize(before.size() + 1);
        } finally {
            categoryService.delete(created.id());
        }

        assertThat(categoryTree().get("all")).isNull();
        assertThat(categoryService.tree()).isEqualTo(before);
    }

    private Cache products() {
        return cacheManager.getCache(CacheNames.PRODUCTS);
    }

    private Cache categoryTree() {
        return cacheManager.getCache(CacheNames.CATEGORY_TREE);
    }
}
