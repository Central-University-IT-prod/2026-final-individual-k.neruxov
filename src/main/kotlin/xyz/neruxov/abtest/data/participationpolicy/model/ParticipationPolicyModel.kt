package xyz.neruxov.abtest.data.participationpolicy.model

import xyz.neruxov.abtest.api.model.ParticipationPolicy
import xyz.neruxov.abtest.data.participationpolicy.enum.ParticipationPrioritizationStrategy
import xyz.neruxov.abtest.data.participationpolicy.enum.toApiStrategy

data class ParticipationPolicyModel(
    val id: Int = 1,
    val maxConcurrentExperiments: Int,
    val cooldownSeconds: Long,
    val prioritizationStrategy: ParticipationPrioritizationStrategy,
)

fun ParticipationPolicyModel.toDto() =
    ParticipationPolicy(
        maxConcurrentExperiments = maxConcurrentExperiments,
        cooldownSeconds = cooldownSeconds,
        prioritizationStrategy = prioritizationStrategy.toApiStrategy(),
    )
