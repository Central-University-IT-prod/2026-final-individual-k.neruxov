package xyz.neruxov.abtest.data.learning.model

import xyz.neruxov.abtest.api.model.Learning
import xyz.neruxov.abtest.data.experiment.enum.ExperimentOutcome
import xyz.neruxov.abtest.data.experiment.enum.toApiOutcome
import xyz.neruxov.abtest.data.experiment.model.ExperimentGuardrailModel
import xyz.neruxov.abtest.data.experiment.model.toDto
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

data class LearningModel(
    val id: UUID? = null,
    val experimentId: UUID,
    val experimentName: String? = null,
    val flagKey: String? = null,
    val outcome: ExperimentOutcome? = null,
    val outcomeComment: String? = null,
    val winnerVariantName: String? = null,
    val primaryMetricKey: String? = null,
    val targetingRule: String? = null,
    val guardrails: List<ExperimentGuardrailModel> = emptyList(),
    val hadGuardrailTriggers: Boolean = false,
    val hypothesis: String,
    val tags: List<String> = emptyList(),
    val reportLink: String? = null,
    val ticketLink: String? = null,
    val notes: String,
    val createdById: UUID,
    val updatedById: UUID? = null,
    val version: Int = 1,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now(),
)

fun LearningModel.toDto() =
    Learning(
        id = id!!,
        experimentId = experimentId,
        experimentName = requireNotNull(experimentName) { "experimentName must be populated" },
        flagKey = requireNotNull(flagKey) { "flagKey must be populated" },
        outcome = requireNotNull(outcome) { "outcome must be populated" }.toApiOutcome(),
        hypothesis = hypothesis,
        notes = notes,
        createdById = createdById,
        createdAt = OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC),
        updatedAt = OffsetDateTime.ofInstant(updatedAt, ZoneOffset.UTC),
        version = version,
        outcomeComment = outcomeComment,
        winnerVariantName = winnerVariantName,
        primaryMetricKey = primaryMetricKey,
        targetingRule = targetingRule,
        guardrails = guardrails.map(ExperimentGuardrailModel::toDto),
        hadGuardrailTriggers = hadGuardrailTriggers,
        tags = tags,
        reportLink = reportLink,
        ticketLink = ticketLink,
        updatedById = updatedById,
    )
