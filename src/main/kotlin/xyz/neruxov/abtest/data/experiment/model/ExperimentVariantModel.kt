package xyz.neruxov.abtest.data.experiment.model

import xyz.neruxov.abtest.api.model.ExperimentVariant
import java.util.UUID

data class ExperimentVariantModel(
    val id: UUID? = null,
    val experimentId: UUID,
    val name: String,
    val value: String,
    val weight: Double,
    val isControl: Boolean,
)

fun ExperimentVariantModel.toDto(
    deserializeValue: (String) -> Any,
): ExperimentVariant =
    ExperimentVariant(
        name = this.name,
        value = deserializeValue(this.value),
        weight = this.weight,
        isControl = this.isControl,
    )
