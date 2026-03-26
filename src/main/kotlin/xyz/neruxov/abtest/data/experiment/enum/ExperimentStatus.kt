package xyz.neruxov.abtest.data.experiment.enum

import xyz.neruxov.abtest.api.model.ExperimentStatus as ApiExperimentStatus

enum class ExperimentStatus {
    DRAFT,
    IN_REVIEW,
    APPROVED,
    RUNNING,
    PAUSED,
    COMPLETED,
    ARCHIVED,
    REJECTED,
}

fun ExperimentStatus.toApiStatus(): ApiExperimentStatus =
    ApiExperimentStatus.valueOf(name)

fun ApiExperimentStatus.toInternalStatus(): ExperimentStatus =
    ExperimentStatus.valueOf(value)
