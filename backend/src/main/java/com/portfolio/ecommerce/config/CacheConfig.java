package com.portfolio.ecommerce.config;

import com.portfolio.ecommerce.admin.dto.DashboardResponse;
import com.portfolio.ecommerce.catalog.dto.CategoryResponse;
import com.portfolio.ecommerce.catalog.dto.ProductResponse;
import com.portfolio.ecommerce.catalog.dto.ProductSummaryResponse;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.cache.RedisCacheWriter;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.type.TypeFactory;

import java.time.Duration;
import java.util.List;

/**
 * Cache-aside no Redis com TTL por cache e serialização JSON tipada (sem serialização Java).
 * Cada cache conhece o tipo exato que guarda, então não há necessidade de type info polimórfico.
 * Listagens paginadas com filtros não são cacheadas: o índice trigram resolve a performance.
 */
@Configuration
@EnableCaching
public class CacheConfig {

    public static final String PRODUCTS = "products";
    public static final String FEATURED_PRODUCTS = "featured-products";
    public static final String CATEGORIES = "categories";
    public static final String DASHBOARD = "dashboard";

    private static final TypeFactory TYPES = TypeFactory.createDefaultInstance();

    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory) {
        RedisCacheConfiguration base = RedisCacheConfiguration.defaultCacheConfig()
                .disableCachingNullValues()
                .prefixCacheNameWith("ecommerce::")
                .serializeKeysWith(RedisSerializationContext.SerializationPair
                        .fromSerializer(new StringRedisSerializer()));

        // A partir do Spring Data Redis 4.1 o writer padrão grava/apaga de forma assíncrona.
        // Aqui queremos consistência imediata: um @CacheEvict precisa valer já na requisição seguinte.
        RedisCacheWriter writer = RedisCacheWriter.create(connectionFactory,
                configurer -> configurer.immediateWrites());

        return RedisCacheManager.RedisCacheManagerBuilder.fromCacheWriter(writer)
                .cacheDefaults(base)
                .withCacheConfiguration(PRODUCTS, withValue(
                        base,
                        new JacksonJsonRedisSerializer<>(TYPES.constructType(ProductResponse.class)),
                        Duration.ofMinutes(30)))
                .withCacheConfiguration(FEATURED_PRODUCTS, withValue(
                        base,
                        new JacksonJsonRedisSerializer<>(
                                listOf(ProductSummaryResponse.class)),
                        Duration.ofMinutes(10)))
                .withCacheConfiguration(CATEGORIES, withValue(
                        base,
                        new JacksonJsonRedisSerializer<>(
                                listOf(CategoryResponse.class)),
                        Duration.ofHours(6)))
                .withCacheConfiguration(DASHBOARD, withValue(
                        base,
                        new JacksonJsonRedisSerializer<>(
                                TYPES.constructType(DashboardResponse.class)),
                        Duration.ofMinutes(5)))
                .build();
    }

    private static JavaType listOf(Class<?> elementType) {
        return TYPES.constructCollectionType(List.class, elementType);
    }

    private static <T> RedisCacheConfiguration withValue(RedisCacheConfiguration base,
                                                         RedisSerializer<T> serializer,
                                                         Duration ttl) {
        return base.serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(serializer))
                .entryTtl(ttl);
    }
}
