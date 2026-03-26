package xyz.neruxov.abtest.data.experiment.model

import xyz.neruxov.abtest.data.experiment.dao.ExperimentMetricEntity
import java.util.UUID

data class ExperimentMetrics(
    val primaryMetricKey: String?,
    val metricKeys: List<String>,
) {
    fun isPrimary(
        metricKey: String,
    ): Boolean =
        primaryMetricKey?.equals(metricKey, ignoreCase = true) == true

    fun allMetricKeys(): List<String> =
        (listOfNotNull(primaryMetricKey) + metricKeys)
            .asSequence()
            .map { key -> key.trim() }
            .filter { key -> key.isNotEmpty() }
            .distinctBy { key -> key.lowercase() }
            .toList()

    fun toEntities(
        experimentId: UUID,
    ): List<ExperimentMetricEntity> =
        buildList {
            primaryMetricKey?.let { metricKey ->
                add(
                    ExperimentMetricEntity(
                        experimentId = experimentId,
                        metricKey = metricKey,
                        isPrimary = true,
                    ),
                )
            }
            metricKeys.forEach { metricKey ->
                add(
                    ExperimentMetricEntity(
                        experimentId = experimentId,
                        metricKey = metricKey,
                        isPrimary = false,
                    ),
                )
            }
        }
}

fun resolveExperimentMetrics(
    rows: List<ExperimentMetricEntity>,
): ExperimentMetrics {
    val primaryMetricKey = rows.firstOrNull { it.isPrimary }?.metricKey
    val metricKeys =
        rows
            .asSequence()
            .filterNot { row -> row.isPrimary }
            .map { row -> row.metricKey }
            .filterNot { metricKey ->
                primaryMetricKey?.equals(metricKey, ignoreCase = true) == true
            }.sorted()
            .toList()

    return ExperimentMetrics(
        primaryMetricKey = primaryMetricKey,
        metricKeys = metricKeys,
    )
}
