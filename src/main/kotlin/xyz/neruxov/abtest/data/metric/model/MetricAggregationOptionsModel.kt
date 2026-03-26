package xyz.neruxov.abtest.data.metric.model

data class MetricAggregationOptionsModel(
    var fieldName: String? = null,
    var percentileValue: Double? = null,
    var denominatorEventTypeKey: String? = null,
)
