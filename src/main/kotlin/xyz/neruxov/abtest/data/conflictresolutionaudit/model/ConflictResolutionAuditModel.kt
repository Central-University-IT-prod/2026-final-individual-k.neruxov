package xyz.neruxov.abtest.data.conflictresolutionaudit.model

import xyz.neruxov.abtest.data.experiment.enum.ExperimentConflictPolicy
import java.time.Instant
import java.util.UUID

data class ConflictResolutionAuditModel(
    val id: UUID? = null,
    val subjectId: String,
    val conflictDomain: String,
    val policy: ExperimentConflictPolicy,
    val winnerExperimentId: UUID,
    val losingExperimentIds: List<UUID>,
    val resolvedAt: Instant = Instant.now(),
)
