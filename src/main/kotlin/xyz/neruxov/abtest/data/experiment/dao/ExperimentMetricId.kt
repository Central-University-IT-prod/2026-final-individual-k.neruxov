package xyz.neruxov.abtest.data.experiment.dao

import java.io.Serializable
import java.util.UUID

data class ExperimentMetricId(
    val experimentId: UUID = UUID(0, 0),
    val metricKey: String = "",
) : Serializable
