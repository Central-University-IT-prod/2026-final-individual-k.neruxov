package xyz.neruxov.abtest.service

import org.springframework.cache.annotation.CacheEvict
import org.springframework.cache.annotation.Cacheable
import org.springframework.stereotype.Service
import xyz.neruxov.abtest.config.CacheNames
import xyz.neruxov.abtest.data.eventtype.dao.EventTypeEntity.Companion.asModel
import xyz.neruxov.abtest.data.eventtype.model.EventTypeModel
import xyz.neruxov.abtest.data.eventtype.repository.EventTypeRepository
import java.util.Locale

@Service
class EventTypeCacheService(
    private val eventTypeRepository: EventTypeRepository,
) {
    fun findByKey(
        key: String,
    ): EventTypeModel? {
        val normalizedKey = normalizeKey(key)
        if (normalizedKey.isEmpty()) {
            return null
        }

        return findByNormalizedKey(normalizedKey)
    }

    fun findAllByKeys(
        keys: Collection<String>,
    ): Map<String, EventTypeModel> {
        val normalizedKeys =
            keys
                .asSequence()
                .map(::normalizeKey)
                .filter { it.isNotEmpty() }
                .toSet()
        if (normalizedKeys.isEmpty()) {
            return emptyMap()
        }

        return eventTypeRepository
            .findAllByNormalizedKeys(normalizedKeys)
            .map { it.asModel() }
            .associateBy { normalizeKey(it.key) }
    }

    @Cacheable(cacheNames = [CacheNames.EVENT_TYPE_BY_KEY], key = "#normalizedKey")
    fun findByNormalizedKey(
        normalizedKey: String,
    ): EventTypeModel? =
        eventTypeRepository.findByKeyIgnoreCase(normalizedKey)?.asModel()

    @CacheEvict(cacheNames = [CacheNames.EVENT_TYPE_BY_KEY], allEntries = true)
    fun evictAll() =
        Unit

    private fun normalizeKey(
        key: String,
    ): String =
        key.trim().lowercase(Locale.ROOT)
}
