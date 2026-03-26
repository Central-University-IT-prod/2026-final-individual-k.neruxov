package xyz.neruxov.abtest.data.metric.enum

import xyz.neruxov.abtest.api.model.MetricStatus as ApiMetricStatus

enum class MetricStatus {
    ACTIVE,
    ARCHIVED,
}

fun MetricStatus.toApiStatus(): ApiMetricStatus =
    ApiMetricStatus.valueOf(name)

fun ApiMetricStatus.toInternalStatus(): MetricStatus =
    MetricStatus.valueOf(value)
