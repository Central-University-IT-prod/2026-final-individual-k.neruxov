package xyz.neruxov.abtest.service

import org.springframework.beans.factory.annotation.Value
import org.springframework.cache.annotation.CacheEvict
import org.springframework.cache.annotation.Cacheable
import org.springframework.cache.annotation.Caching
import org.springframework.stereotype.Service
import xyz.neruxov.abtest.config.CacheNames
import xyz.neruxov.abtest.data.experiment.dao.ExperimentEntity.Companion.asModel
import xyz.neruxov.abtest.data.experiment.dao.ExperimentVariantEntity.Companion.asModel
import xyz.neruxov.abtest.data.experiment.enum.ExperimentStatus
import xyz.neruxov.abtest.data.experiment.model.ExperimentModel
import xyz.neruxov.abtest.data.experiment.model.ExperimentVariantModel
import xyz.neruxov.abtest.data.experiment.repository.ExperimentRepository
import xyz.neruxov.abtest.data.experiment.repository.ExperimentVariantRepository
import xyz.neruxov.abtest.data.featureflag.dao.FeatureFlagEntity.Companion.asModel
import xyz.neruxov.abtest.data.featureflag.model.FeatureFlagModel
import xyz.neruxov.abtest.data.featureflag.repository.FeatureFlagRepository
import java.util.UUID

@Service
class DecisionCacheService(
    private val featureFlagRepository: FeatureFlagRepository,
    private val experimentRepository: ExperimentRepository,
    private val experimentVariantRepository: ExperimentVariantRepository,
    @param:Value("\${abtest.decide-cache.enabled:true}")
    private val decideCacheEnabled: Boolean,
) {
    fun resolveFlagsByKeys(
        flagKeys: Set<String>,
    ): Map<String, FeatureFlagModel> {
        if (flagKeys.isEmpty()) {
            return emptyMap()
        }
        if (!decideCacheEnabled) {
            return featureFlagRepository
                .findAllByKeyIn(flagKeys)
                .map { it.asModel() }
                .associateBy { it.key }
        }

        return flagKeys
            .mapNotNull { flagKey ->
                findFlagByKey(flagKey)?.let { model -> flagKey to model }
            }.toMap()
    }

    fun resolveRunningExperimentsByFlagKeys(
        flagKeys: Set<String>,
    ): Map<String, ExperimentModel> {
        if (flagKeys.isEmpty()) {
            return emptyMap()
        }
        if (!decideCacheEnabled) {
            return experimentRepository
                .findAllByStatusAndFlagKeyIn(
                    status = ExperimentStatus.RUNNING,
                    flagKeys = flagKeys,
                ).map { it.asModel(primaryMetricKey = null, metricKeys = emptyList()) }
                .associateBy { it.flagKey }
        }

        return flagKeys
            .mapNotNull { flagKey ->
                findRunningExperimentByFlagKey(flagKey)?.let { model -> flagKey to model }
            }.toMap()
    }

    fun resolveVariantsByExperimentIds(
        experimentIds: Set<UUID>,
    ): Map<UUID, List<ExperimentVariantModel>> {
        if (experimentIds.isEmpty()) {
            return emptyMap()
        }
        if (!decideCacheEnabled) {
            return experimentVariantRepository
                .findAllByExperimentIdIn(experimentIds)
                .map { it.asModel() }
                .groupBy { it.experimentId }
                .mapValues { (_, variants) -> variants.sortedBy { it.name } }
        }

        return experimentIds.associateWith { experimentId ->
            findVariantsByExperimentId(experimentId)
        }
    }

    @Cacheable(cacheNames = [CacheNames.DECIDE_FLAG_BY_KEY], key = "#flagKey")
    fun findFlagByKey(
        flagKey: String,
    ): FeatureFlagModel? =
        featureFlagRepository.findByKey(flagKey)?.asModel()

    @Cacheable(cacheNames = [CacheNames.DECIDE_RUNNING_EXPERIMENT_BY_FLAG_KEY], key = "#flagKey")
    fun findRunningExperimentByFlagKey(
        flagKey: String,
    ): ExperimentModel? =
        experimentRepository
            .findByStatusAndFlagKey(
                status = ExperimentStatus.RUNNING,
                flagKey = flagKey,
            )?.asModel(primaryMetricKey = null, metricKeys = emptyList())

    @Cacheable(cacheNames = [CacheNames.DECIDE_VARIANTS_BY_EXPERIMENT_ID], key = "#experimentId")
    fun findVariantsByExperimentId(
        experimentId: UUID,
    ): List<ExperimentVariantModel> =
        experimentVariantRepository
            .findAllByExperimentIdOrderByNameAsc(experimentId)
            .map { it.asModel() }

    @Caching(
        evict = [
            CacheEvict(cacheNames = [CacheNames.DECIDE_FLAG_BY_KEY], allEntries = true),
            CacheEvict(cacheNames = [CacheNames.DECIDE_RUNNING_EXPERIMENT_BY_FLAG_KEY], allEntries = true),
            CacheEvict(cacheNames = [CacheNames.DECIDE_VARIANTS_BY_EXPERIMENT_ID], allEntries = true),
        ],
    )
    fun evictAll() =
        Unit
}
