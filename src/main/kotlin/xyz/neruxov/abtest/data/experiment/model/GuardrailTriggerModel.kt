package xyz.neruxov.abtest.data.experiment.model

import xyz.neruxov.abtest.api.model.GuardrailTrigger
import xyz.neruxov.abtest.data.experiment.enum.GuardrailAction
import xyz.neruxov.abtest.data.experiment.enum.toApiAction
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

data class GuardrailTriggerModel(
    val id: UUID? = null,
    val experimentId: UUID,
    val metricKey: String,
    val threshold: Double,
    val windowSeconds: Long,
    val action: GuardrailAction,
    val actualValue: Double,
    val triggeredAt: Instant = Instant.now(),
)

fun GuardrailTriggerModel.toDto() =
    GuardrailTrigger(
        id = this.id!!,
        experimentId = this.experimentId,
        metricKey = this.metricKey,
        threshold = this.threshold,
        windowSeconds = this.windowSeconds,
        action = this.action.toApiAction(),
        actualValue = this.actualValue,
        triggeredAt = OffsetDateTime.ofInstant(this.triggeredAt, ZoneOffset.UTC),
    )
