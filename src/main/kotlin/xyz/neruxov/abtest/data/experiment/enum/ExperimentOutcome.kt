package xyz.neruxov.abtest.data.experiment.enum

import xyz.neruxov.abtest.api.model.ExperimentOutcome as ApiExperimentOutcome

enum class ExperimentOutcome {
    ROLLOUT_WINNER,
    ROLLBACK,
    NO_EFFECT,
}

fun ExperimentOutcome.toApiOutcome(): ApiExperimentOutcome =
    ApiExperimentOutcome.valueOf(name)

fun ApiExperimentOutcome.toInternalOutcome(): ExperimentOutcome =
    ExperimentOutcome.valueOf(value)
