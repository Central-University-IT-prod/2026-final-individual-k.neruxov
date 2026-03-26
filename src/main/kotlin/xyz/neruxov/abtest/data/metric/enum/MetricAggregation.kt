package xyz.neruxov.abtest.data.metric.enum

import xyz.neruxov.abtest.api.model.MetricAggregation as ApiMetricAggregation

enum class MetricAggregation {
    COUNT,
    SUM,
    AVERAGE,
    RATIO,
    PERCENTILE,
}

fun MetricAggregation.toApiAggregation(): ApiMetricAggregation =
    ApiMetricAggregation.valueOf(name)

fun ApiMetricAggregation.toInternalAggregation(): MetricAggregation =
    MetricAggregation.valueOf(value)
