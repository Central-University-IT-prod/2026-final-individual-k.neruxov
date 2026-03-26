package xyz.neruxov.abtest.data.experiment.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.OneToMany
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import xyz.neruxov.abtest.data.experiment.enum.ExperimentConflictPolicy
import xyz.neruxov.abtest.data.experiment.enum.ExperimentOutcome
import xyz.neruxov.abtest.data.experiment.enum.ExperimentStatus
import xyz.neruxov.abtest.data.experiment.model.ExperimentModel
import xyz.neruxov.abtest.data.experiment.model.resolveExperimentMetrics
import xyz.neruxov.abtest.util.model.EntityConverter
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "experiments")
data class ExperimentEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(name = "flag_key", nullable = false)
    val flagKey: String,
    @Column(nullable = false)
    var name: String,
    @Column(nullable = true)
    var description: String? = null,
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: ExperimentStatus,
    @Column(nullable = false)
    var version: Int,
    @Column(name = "audience_percentage", nullable = false)
    var audiencePercentage: Double,
    @Column(name = "targeting_rule", nullable = true)
    var targetingRule: String? = null,
    @Column(name = "conflict_domains", nullable = true)
    var conflictDomainsPayload: String? = null,
    @Enumerated(EnumType.STRING)
    @Column(name = "conflict_policy", nullable = true)
    var conflictPolicy: ExperimentConflictPolicy? = null,
    @Column(name = "conflict_priority", nullable = true)
    var conflictPriority: Int? = null,
    @Column(name = "conflict_bid", nullable = true)
    var conflictBid: Double? = null,
    @Enumerated(EnumType.STRING)
    @Column(nullable = true)
    var outcome: ExperimentOutcome? = null,
    @Column(name = "outcome_comment", nullable = true)
    var outcomeComment: String? = null,
    @Column(name = "winner_variant_name", nullable = true)
    var winnerVariantName: String? = null,
    @Column(name = "created_by_id", nullable = false)
    val createdById: UUID,
    @Column(name = "created_at", nullable = false)
    var createdAt: Instant = Instant.now(),
    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now(),
    @field:OneToMany(fetch = FetchType.EAGER)
    @field:JoinColumn(name = "experiment_id", referencedColumnName = "id", insertable = false, updatable = false)
    var metrics: MutableList<ExperimentMetricEntity> = mutableListOf(),
) {
    @PrePersist
    fun prePersist() {
        val now = Instant.now()
        createdAt = now
        updatedAt = now
    }

    @PreUpdate
    fun preUpdate() {
        updatedAt = Instant.now()
    }

    companion object : EntityConverter<ExperimentModel, ExperimentEntity> {
        override fun ExperimentEntity.asModel(): ExperimentModel {
            val resolvedMetrics = resolveExperimentMetrics(metrics)
            return asModel(
                primaryMetricKey = resolvedMetrics.primaryMetricKey,
                metricKeys = resolvedMetrics.metricKeys,
            )
        }

        fun ExperimentEntity.asModel(
            primaryMetricKey: String? = null,
            metricKeys: List<String> = emptyList(),
        ) =
            ExperimentModel(
                id = id,
                flagKey = flagKey,
                name = name,
                description = description,
                status = status,
                version = version,
                audiencePercentage = audiencePercentage,
                targetingRule = targetingRule,
                primaryMetricKey = primaryMetricKey,
                metricKeys = metricKeys,
                conflictDomains = parseConflictDomains(conflictDomainsPayload),
                conflictPolicy = conflictPolicy,
                conflictPriority = conflictPriority,
                conflictBid = conflictBid,
                outcome = outcome,
                outcomeComment = outcomeComment,
                winnerVariantName = winnerVariantName,
                createdById = createdById,
                createdAt = createdAt,
                updatedAt = updatedAt,
            )

        override fun ExperimentModel.asEntity() =
            ExperimentEntity(
                id = id,
                flagKey = flagKey,
                name = name,
                description = description,
                status = status,
                version = version,
                audiencePercentage = audiencePercentage,
                targetingRule = targetingRule,
                conflictDomainsPayload = serializeConflictDomains(conflictDomains),
                conflictPolicy = conflictPolicy,
                conflictPriority = conflictPriority,
                conflictBid = conflictBid,
                outcome = outcome,
                outcomeComment = outcomeComment,
                winnerVariantName = winnerVariantName,
                createdById = createdById,
                createdAt = createdAt,
                updatedAt = updatedAt,
            )
    }
}

private fun parseConflictDomains(
    payload: String?,
): List<String> {
    if (payload.isNullOrBlank()) {
        return emptyList()
    }

    return payload
        .split(",")
        .map { it.trim() }
        .filter { it.isNotEmpty() }
}

private fun serializeConflictDomains(
    conflictDomains: List<String>,
): String? {
    if (conflictDomains.isEmpty()) {
        return null
    }

    return conflictDomains.joinToString(",")
}
