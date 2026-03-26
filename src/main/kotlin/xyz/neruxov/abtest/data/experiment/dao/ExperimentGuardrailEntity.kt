package xyz.neruxov.abtest.data.experiment.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.Table
import xyz.neruxov.abtest.data.experiment.enum.GuardrailAction
import xyz.neruxov.abtest.data.experiment.model.ExperimentGuardrailModel
import xyz.neruxov.abtest.util.model.EntityConverter
import java.util.UUID

@Entity
@Table(name = "experiment_guardrails")
data class ExperimentGuardrailEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(name = "experiment_id", nullable = false)
    val experimentId: UUID,
    @Column(name = "metric_key", nullable = false)
    val metricKey: String,
    @Column(nullable = false)
    val threshold: Double,
    @Column(name = "window_seconds", nullable = false)
    val windowSeconds: Long,
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    val action: GuardrailAction,
) {
    companion object : EntityConverter<ExperimentGuardrailModel, ExperimentGuardrailEntity> {
        override fun ExperimentGuardrailEntity.asModel() =
            ExperimentGuardrailModel(
                id = id,
                experimentId = experimentId,
                metricKey = metricKey,
                threshold = threshold,
                windowSeconds = windowSeconds,
                action = action,
            )

        override fun ExperimentGuardrailModel.asEntity() =
            ExperimentGuardrailEntity(
                id = id,
                experimentId = experimentId,
                metricKey = metricKey,
                threshold = threshold,
                windowSeconds = windowSeconds,
                action = action,
            )
    }
}
