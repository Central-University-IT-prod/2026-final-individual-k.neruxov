package xyz.neruxov.abtest.data.experiment.enum

import xyz.neruxov.abtest.api.model.ConflictPolicy

enum class ExperimentConflictPolicy {
    MUTUAL_EXCLUSION,
    PRIORITY_TIERS,
    BID,
}

fun ExperimentConflictPolicy.toApiConflictPolicy(): ConflictPolicy =
    ConflictPolicy.valueOf(name)

fun ConflictPolicy.toInternalConflictPolicy(): ExperimentConflictPolicy =
    ExperimentConflictPolicy.valueOf(value)
