package xyz.neruxov.abtest.data.experiment.model

import xyz.neruxov.abtest.api.model.Experiment
import xyz.neruxov.abtest.api.model.ExperimentVariant
import xyz.neruxov.abtest.api.model.GuardrailConfig
import xyz.neruxov.abtest.data.experiment.enum.ExperimentConflictPolicy
import xyz.neruxov.abtest.data.experiment.enum.ExperimentOutcome
import xyz.neruxov.abtest.data.experiment.enum.ExperimentStatus
import xyz.neruxov.abtest.data.experiment.enum.toApiConflictPolicy
import xyz.neruxov.abtest.data.experiment.enum.toApiOutcome
import xyz.neruxov.abtest.data.experiment.enum.toApiStatus
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

data class ExperimentModel(
    val id: UUID? = null,
    val flagKey: String,
    val name: String,
    val description: String? = null,
    val status: ExperimentStatus,
    val version: Int,
    val audiencePercentage: Double,
    val targetingRule: String? = null,
    val primaryMetricKey: String? = null,
    val metricKeys: List<String> = emptyList(),
    val conflictDomains: List<String> = emptyList(),
    val conflictPolicy: ExperimentConflictPolicy? = null,
    val conflictPriority: Int? = null,
    val conflictBid: Double? = null,
    val outcome: ExperimentOutcome? = null,
    val outcomeComment: String? = null,
    val winnerVariantName: String? = null,
    val createdById: UUID,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now(),
)

fun ExperimentModel.toDto(
    variants: List<ExperimentVariant> = emptyList(),
    guardrails: List<GuardrailConfig> = emptyList(),
) =
    Experiment(
        id = this.id!!,
        flagKey = this.flagKey,
        name = this.name,
        description = this.description,
        status = this.status.toApiStatus(),
        version = this.version,
        audiencePercentage = this.audiencePercentage,
        variants = variants,
        targetingRule = this.targetingRule,
        primaryMetricKey = this.primaryMetricKey,
        metricKeys = this.metricKeys,
        guardrails = guardrails,
        conflictDomains = this.conflictDomains.ifEmpty { null },
        conflictPolicy = this.conflictPolicy?.toApiConflictPolicy(),
        conflictPriority = this.conflictPriority,
        conflictBid = this.conflictBid,
        outcome = this.outcome?.toApiOutcome(),
        outcomeComment = this.outcomeComment,
        winnerVariantName = this.winnerVariantName,
        createdById = this.createdById,
        createdAt = OffsetDateTime.ofInstant(this.createdAt, ZoneOffset.UTC),
        updatedAt = OffsetDateTime.ofInstant(this.updatedAt, ZoneOffset.UTC),
    )
