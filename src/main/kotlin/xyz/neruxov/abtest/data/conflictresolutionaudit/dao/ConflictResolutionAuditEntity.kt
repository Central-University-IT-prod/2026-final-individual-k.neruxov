package xyz.neruxov.abtest.data.conflictresolutionaudit.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.Table
import xyz.neruxov.abtest.data.conflictresolutionaudit.model.ConflictResolutionAuditModel
import xyz.neruxov.abtest.data.experiment.enum.ExperimentConflictPolicy
import xyz.neruxov.abtest.util.model.EntityConverter
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "conflict_resolution_audits")
data class ConflictResolutionAuditEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(name = "subject_id", nullable = false)
    val subjectId: String,
    @Column(name = "conflict_domain", nullable = false)
    val conflictDomain: String,
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    val policy: ExperimentConflictPolicy,
    @Column(name = "winner_experiment_id", nullable = false)
    val winnerExperimentId: UUID,
    @Column(name = "losing_experiment_ids", nullable = false)
    val losingExperimentIdsPayload: String,
    @Column(name = "resolved_at", nullable = false)
    var resolvedAt: Instant = Instant.now(),
) {
    @PrePersist
    fun prePersist() {
        resolvedAt = Instant.now()
    }

    companion object : EntityConverter<ConflictResolutionAuditModel, ConflictResolutionAuditEntity> {
        override fun ConflictResolutionAuditEntity.asModel() =
            ConflictResolutionAuditModel(
                id = id,
                subjectId = subjectId,
                conflictDomain = conflictDomain,
                policy = policy,
                winnerExperimentId = winnerExperimentId,
                losingExperimentIds = parseLosingExperimentIds(losingExperimentIdsPayload),
                resolvedAt = resolvedAt,
            )

        override fun ConflictResolutionAuditModel.asEntity() =
            ConflictResolutionAuditEntity(
                id = id,
                subjectId = subjectId,
                conflictDomain = conflictDomain,
                policy = policy,
                winnerExperimentId = winnerExperimentId,
                losingExperimentIdsPayload = serializeLosingExperimentIds(losingExperimentIds),
                resolvedAt = resolvedAt,
            )
    }
}

private fun parseLosingExperimentIds(
    payload: String,
): List<UUID> {
    if (payload.isBlank()) {
        return emptyList()
    }

    return payload
        .split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map(UUID::fromString)
}

private fun serializeLosingExperimentIds(
    ids: List<UUID>,
): String =
    ids.joinToString(",")
