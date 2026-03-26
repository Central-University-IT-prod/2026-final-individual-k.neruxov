package xyz.neruxov.abtest.data.experiment.model

import xyz.neruxov.abtest.api.model.GuardrailConfig
import xyz.neruxov.abtest.data.experiment.enum.GuardrailAction
import xyz.neruxov.abtest.data.experiment.enum.toApiAction
import java.util.UUID

data class ExperimentGuardrailModel(
    val id: UUID? = null,
    val experimentId: UUID,
    val metricKey: String,
    val threshold: Double,
    val windowSeconds: Long,
    val action: GuardrailAction,
)

fun ExperimentGuardrailModel.toDto() =
    GuardrailConfig(
        metricKey = this.metricKey,
        threshold = this.threshold,
        windowSeconds = this.windowSeconds,
        action = this.action.toApiAction(),
    )
