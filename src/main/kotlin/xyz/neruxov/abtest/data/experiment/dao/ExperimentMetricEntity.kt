package xyz.neruxov.abtest.data.experiment.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.Table
import java.util.UUID

@Entity
@Table(name = "experiment_metrics")
@IdClass(ExperimentMetricId::class)
data class ExperimentMetricEntity(
    @Id
    @Column(name = "experiment_id", nullable = false)
    val experimentId: UUID,
    @Id
    @Column(name = "metric_key", nullable = false)
    val metricKey: String,
    @Column(name = "is_primary", nullable = false)
    val isPrimary: Boolean,
)
