package xyz.neruxov.abtest.data.participationpolicy.enum

import xyz.neruxov.abtest.api.model.PrioritizationStrategy

enum class ParticipationPrioritizationStrategy {
    OLDEST,
    RANDOM,
    LEAST_PARTICIPANTS,
}

fun ParticipationPrioritizationStrategy.toApiStrategy(): PrioritizationStrategy =
    PrioritizationStrategy.valueOf(name)

fun PrioritizationStrategy.toInternalStrategy(): ParticipationPrioritizationStrategy =
    ParticipationPrioritizationStrategy.valueOf(value)
