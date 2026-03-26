// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.config

import com.github.benmanes.caffeine.cache.Cache
import com.github.benmanes.caffeine.cache.Caffeine
import org.springframework.beans.factory.annotation.Value
import org.springframework.cache.CacheManager
import org.springframework.cache.annotation.EnableCaching
import org.springframework.cache.caffeine.CaffeineCacheManager
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.util.concurrent.TimeUnit

@EnableCaching
@Configuration
class CacheConfig {
    @Bean
    fun cacheManager(
        @Value("\${abtest.decide-cache.ttl-seconds:300}") decideCacheTtlSeconds: Long,
        @Value("\${abtest.decide-cache.flags-max-size:50000}") flagsCacheMaxSize: Long,
        @Value("\${abtest.decide-cache.experiments-max-size:50000}") experimentsCacheMaxSize: Long,
        @Value("\${abtest.decide-cache.variants-max-size:100000}") variantsCacheMaxSize: Long,
        @Value("\${abtest.auth-cache.ttl-seconds:300}") authCacheTtlSeconds: Long,
        @Value("\${abtest.auth-cache.users-max-size:50000}") authUsersCacheMaxSize: Long,
        @Value("\${abtest.event-type-cache.ttl-seconds:300}") eventTypeCacheTtlSeconds: Long,
        @Value("\${abtest.event-type-cache.max-size:10000}") eventTypeCacheMaxSize: Long,
    ): CacheManager {
        val manager = CaffeineCacheManager()
        manager.isAllowNullValues = true

        registerCache(manager, CacheNames.DECIDE_FLAG_BY_KEY, flagsCacheMaxSize, decideCacheTtlSeconds)
        registerCache(
            manager,
            CacheNames.DECIDE_RUNNING_EXPERIMENT_BY_FLAG_KEY,
            experimentsCacheMaxSize,
            decideCacheTtlSeconds,
        )
        registerCache(manager, CacheNames.DECIDE_VARIANTS_BY_EXPERIMENT_ID, variantsCacheMaxSize, decideCacheTtlSeconds)
        registerCache(manager, CacheNames.AUTH_USER_BY_ID, authUsersCacheMaxSize, authCacheTtlSeconds)
        registerCache(manager, CacheNames.EVENT_TYPE_BY_KEY, eventTypeCacheMaxSize, eventTypeCacheTtlSeconds)

        manager.setCaffeine(Caffeine.newBuilder().maximumSize(1000))
        return manager
    }

    private fun registerCache(
        manager: CaffeineCacheManager,
        cacheName: String,
        maxSize: Long,
        ttlSeconds: Long,
    ) {
        manager.registerCustomCache(
            cacheName,
            buildCache(maxSize, ttlSeconds),
        )
    }

    private fun buildCache(
        maxSize: Long,
        ttlSeconds: Long,
    ): Cache<Any, Any> =
        Caffeine
            .newBuilder()
            .maximumSize(maxSize.coerceAtLeast(1))
            .expireAfterWrite(ttlSeconds.coerceAtLeast(1), TimeUnit.SECONDS)
            .build()
}
