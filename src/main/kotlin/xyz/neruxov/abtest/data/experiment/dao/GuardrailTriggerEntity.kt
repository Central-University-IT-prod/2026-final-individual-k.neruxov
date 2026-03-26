package xyz.neruxov.abtest.data.experiment.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.Table
import xyz.neruxov.abtest.data.experiment.enum.GuardrailAction
import xyz.neruxov.abtest.data.experiment.model.GuardrailTriggerModel
import xyz.neruxov.abtest.util.model.EntityConverter
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "guardrail_triggers")
data class GuardrailTriggerEntity(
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
    @Column(name = "actual_value", nullable = false)
    val actualValue: Double,
    @Column(name = "triggered_at", nullable = false)
    var triggeredAt: Instant = Instant.now(),
) {
    @PrePersist
    fun prePersist() {
        triggeredAt = Instant.now()
    }

    companion object : EntityConverter<GuardrailTriggerModel, GuardrailTriggerEntity> {
        override fun GuardrailTriggerEntity.asModel() =
            GuardrailTriggerModel(
                id = id,
                experimentId = experimentId,
                metricKey = metricKey,
                threshold = threshold,
                windowSeconds = windowSeconds,
                action = action,
                actualValue = actualValue,
                triggeredAt = triggeredAt,
            )

        override fun GuardrailTriggerModel.asEntity() =
            GuardrailTriggerEntity(
                id = id,
                experimentId = experimentId,
                metricKey = metricKey,
                threshold = threshold,
                windowSeconds = windowSeconds,
                action = action,
                actualValue = actualValue,
                triggeredAt = triggeredAt,
            )
    }
}
