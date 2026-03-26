package xyz.neruxov.abtest.data.metric.model

import xyz.neruxov.abtest.api.model.Metric
import xyz.neruxov.abtest.api.model.MetricAggregationOptions
import xyz.neruxov.abtest.data.metric.enum.MetricAggregation
import xyz.neruxov.abtest.data.metric.enum.MetricStatus
import xyz.neruxov.abtest.data.metric.enum.toApiAggregation
import xyz.neruxov.abtest.data.metric.enum.toApiStatus
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

data class MetricModel(
    val id: UUID? = null,
    val key: String,
    val name: String,
    val description: String?,
    val status: MetricStatus,
    val aggregation: MetricAggregation,
    val eventTypeKey: String,
    val aggregationOptions: MetricAggregationOptionsModel?,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now(),
)

fun MetricModel.toDto(
    deserializeAggregationOptions: (MetricAggregationOptionsModel?) -> MetricAggregationOptions?,
) =
    Metric(
        id = id!!,
        key = key,
        name = name,
        description = description,
        status = status.toApiStatus(),
        aggregation = aggregation.toApiAggregation(),
        eventTypeKey = eventTypeKey,
        aggregationOptions = deserializeAggregationOptions(aggregationOptions),
        createdAt = OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC),
        updatedAt = OffsetDateTime.ofInstant(updatedAt, ZoneOffset.UTC),
    )
