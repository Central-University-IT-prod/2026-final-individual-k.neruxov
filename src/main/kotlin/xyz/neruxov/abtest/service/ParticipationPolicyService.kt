package xyz.neruxov.abtest.service

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import xyz.neruxov.abtest.api.model.ParticipationPolicy
import xyz.neruxov.abtest.api.model.SetParticipationPolicyRequest
import xyz.neruxov.abtest.data.participationpolicy.dao.ParticipationPolicyEntity
import xyz.neruxov.abtest.data.participationpolicy.dao.ParticipationPolicyEntity.Companion.asEntity
import xyz.neruxov.abtest.data.participationpolicy.dao.ParticipationPolicyEntity.Companion.asModel
import xyz.neruxov.abtest.data.participationpolicy.enum.ParticipationPrioritizationStrategy
import xyz.neruxov.abtest.data.participationpolicy.enum.toInternalStrategy
import xyz.neruxov.abtest.data.participationpolicy.model.ParticipationPolicyModel
import xyz.neruxov.abtest.data.participationpolicy.model.toDto
import xyz.neruxov.abtest.data.participationpolicy.repository.ParticipationPolicyRepository

@Service
class ParticipationPolicyService(
    private val participationPolicyRepository: ParticipationPolicyRepository,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    fun resolve(): ParticipationPolicyModel =
        participationPolicyRepository
            .findById(DATABASE_ID)
            .orElse(DEFAULT_POLICY_ENTITY)
            .asModel()

    fun get(): ParticipationPolicy =
        resolve().toDto()

    @Transactional
    fun set(
        request: SetParticipationPolicyRequest,
    ): ParticipationPolicy {
        val previous = resolve()
        val updated =
            ParticipationPolicyModel(
                id = DATABASE_ID,
                maxConcurrentExperiments = request.maxConcurrentExperiments,
                cooldownSeconds = request.cooldownSeconds,
                prioritizationStrategy = request.prioritizationStrategy.toInternalStrategy(),
            )

        val saved = participationPolicyRepository.save(updated.asEntity()).asModel()
        logger
            .atInfo()
            .setMessage("participation_policy_updated")
            .addKeyValue("max_concurrent_before", previous.maxConcurrentExperiments)
            .addKeyValue("max_concurrent_after", saved.maxConcurrentExperiments)
            .addKeyValue("cooldown_seconds_before", previous.cooldownSeconds)
            .addKeyValue("cooldown_seconds_after", saved.cooldownSeconds)
            .addKeyValue("prioritization_before", previous.prioritizationStrategy.name)
            .addKeyValue("prioritization_after", saved.prioritizationStrategy.name)
            .log()
        return saved.toDto()
    }

    companion object {
        private const val DATABASE_ID = 1
        private val DEFAULT_POLICY_ENTITY =
            ParticipationPolicyEntity(
                id = DATABASE_ID,
                maxConcurrentExperiments = 3,
                cooldownSeconds = 86400,
                prioritizationStrategy = ParticipationPrioritizationStrategy.OLDEST,
            )
    }
}
