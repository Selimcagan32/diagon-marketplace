package com.selimcagan.diagon.common.config;

import com.selimcagan.diagon.catalog.CategoryTreeResponse;
import com.selimcagan.diagon.catalog.ProductResponse;
import com.selimcagan.diagon.catalog.ProductSummaryResponse;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.cache.interceptor.LoggingCacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.cache.RedisCacheWriter;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext.SerializationPair;
import org.springframework.data.redis.serializer.RedisSerializer;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Redis önbelleği. Her önbellek kendi tipiyle JSON olarak yazılır (sınıf adı JSON'a girmez)
 * ve kendi süresiyle kendiliğinden silinir. Veri değişince ilgili kayıt silinir;
 * süre, silmenin kaçırıldığı durumlar için ikinci güvencedir.
 */
@Configuration
@EnableCaching
public class CacheConfig implements CachingConfigurer {

    static final Duration PRODUCTS_TTL = Duration.ofMinutes(10);
    static final Duration CATEGORY_TREE_TTL = Duration.ofHours(1);
    /** Çok satanlar her satışta değişebilir; liste en fazla 5 dakika eski kalır. */
    static final Duration BEST_SELLERS_TTL = Duration.ofMinutes(5);

    @Bean
    CacheManager cacheManager(RedisConnectionFactory connectionFactory, JsonMapper jsonMapper) {
        JavaType categoryTree = jsonMapper.getTypeFactory()
                .constructCollectionType(List.class, CategoryTreeResponse.class);
        JavaType productSummaries = jsonMapper.getTypeFactory()
                .constructCollectionType(List.class, ProductSummaryResponse.class);
        // Yazma ve silme hemen yapılır. Varsayılanda arka planda yapılır; geciken bir silme,
        // ondan sonra önbelleğe yazılmış güncel kaydı silebilir ya da eski kaydı bırakabilir.
        RedisCacheWriter cacheWriter = RedisCacheWriter.create(connectionFactory,
                RedisCacheWriter.RedisCacheWriterConfigurer::immediateWrites);
        return RedisCacheManager.builder(cacheWriter)
                .withInitialCacheConfigurations(Map.of(
                        CacheNames.PRODUCTS, config(PRODUCTS_TTL,
                                new JacksonJsonRedisSerializer<>(jsonMapper, ProductResponse.class)),
                        CacheNames.CATEGORY_TREE, config(CATEGORY_TREE_TTL,
                                new JacksonJsonRedisSerializer<>(jsonMapper, categoryTree)),
                        CacheNames.BEST_SELLERS, config(BEST_SELLERS_TTL,
                                new JacksonJsonRedisSerializer<>(jsonMapper, productSummaries))))
                // Tanımlı olmayan bir önbellek adı yazım hatasıdır; sessizce yeni önbellek açılmaz.
                .disableCreateOnMissingCache()
                // Silme, veritabanı transaction'ı commit olduktan sonra yapılır; aksi halde
                // commit'ten önce gelen bir okuma eski veriyi yeniden önbelleğe yazabilirdi.
                .transactionAware()
                .build();
    }

    /**
     * Redis'e ulaşılamazsa hata loglanır ve istek veritabanından cevaplanır;
     * önbellek çökünce site çökmez.
     */
    @Override
    public CacheErrorHandler errorHandler() {
        return new LoggingCacheErrorHandler();
    }

    private static RedisCacheConfiguration config(Duration ttl, RedisSerializer<?> serializer) {
        return RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(ttl)
                .disableCachingNullValues()
                .prefixCacheNameWith("cache:")
                .serializeValuesWith(SerializationPair.fromSerializer(serializer));
    }
}
