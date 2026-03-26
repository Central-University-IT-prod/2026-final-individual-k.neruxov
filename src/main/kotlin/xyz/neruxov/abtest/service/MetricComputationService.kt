package xyz.neruxov.abtest.service

import com.fasterxml.jackson.databind.JsonNode
import org.springframework.stereotype.Service
import xyz.neruxov.abtest.api.model.MetricDataPoint
import xyz.neruxov.abtest.data.eventtype.repository.EventTypeRepository
import xyz.neruxov.abtest.data.metric.enum.MetricAggregation
import xyz.neruxov.abtest.data.metric.model.MetricModel
import java.time.OffsetDateTime
import kotlin.math.ceil
import kotlin.math.floor

@Service
class MetricComputationService(
    private val eventTypeRepository: EventTypeRepository,
) {
    fun compute(
        metric: MetricModel,
        events: List<ReportEvent>,
    ): Double =
        computeValue(metric = metric, events = events)

    fun computeByBuckets(
        metric: MetricModel,
        eventsByBucket: Map<OffsetDateTime, List<ReportEvent>>,
        bucketStarts: List<OffsetDateTime>,
    ): List<MetricDataPoint> =
        bucketStarts.map { bucketStart ->
            MetricDataPoint(
                timestamp = bucketStart,
                value =
                    computeValue(
                        metric = metric,
                        events = eventsByBucket[bucketStart].orEmpty(),
                    ),
            )
        }

    private fun computeValue(
        metric: MetricModel,
        events: List<ReportEvent>,
    ): Double {
        val options = metric.aggregationOptions
        val denominatorEventTypeKey = options?.denominatorEventTypeKey
        val fieldName = options?.fieldName
        val percentileValue = options?.percentileValue

        val numeratorEvents =
            eventsForType(
                events = events,
                eventTypeKey = metric.eventTypeKey,
            )

        return when (metric.aggregation) {
            MetricAggregation.COUNT -> {
                numeratorEvents.size.toDouble()
            }

            MetricAggregation.SUM -> {
                numericValues(numeratorEvents, fieldName).sum()
            }

            MetricAggregation.AVERAGE -> {
                numericValues(numeratorEvents, fieldName).averageOrZero()
            }

            MetricAggregation.RATIO -> {
                val denominatorEvents =
                    eventsForType(
                        events = events,
                        eventTypeKey = denominatorEventTypeKey,
                    )

                val denominator = denominatorEvents.size.toDouble()
                if (denominator == 0.0) {
                    0.0
                } else {
                    numeratorEvents.size.toDouble() / denominator
                }
            }

            MetricAggregation.PERCENTILE -> {
                percentile(
                    values = numericValues(numeratorEvents, fieldName),
                    percentile = percentileValue ?: 0.0,
                )
            }
        }
    }

    private fun eventsForType(
        events: List<ReportEvent>,
        eventTypeKey: String?,
    ): List<ReportEvent> {
        if (eventTypeKey.isNullOrBlank()) {
            return emptyList()
        }

        val normalizedEventTypeKey = eventTypeKey.trim()
        val requiresExposure = eventTypeRepository.findByKeyIgnoreCase(normalizedEventTypeKey)?.requiresExposure == true

        return events.filter { event ->
            event.eventTypeKey.equals(normalizedEventTypeKey, ignoreCase = true) &&
                (!requiresExposure || event.attributed)
        }
    }

    private fun numericValues(
        events: List<ReportEvent>,
        fieldName: String?,
    ): List<Double> {
        if (fieldName.isNullOrBlank()) {
            return emptyList()
        }

        return events.mapNotNull { event ->
            event.properties
                ?.get(fieldName)
                ?.takeIf { it.isNumber }
                ?.asDouble()
        }
    }

    private fun percentile(
        values: List<Double>,
        percentile: Double,
    ): Double {
        if (values.isEmpty()) {
            return 0.0
        }

        val sorted = values.sorted()
        if (percentile <= 0.0) {
            return sorted.first()
        }

        if (percentile >= 100.0) {
            return sorted.last()
        }

        val rank = (percentile / 100.0) * (sorted.size - 1).toDouble()
        val lowerIndex = floor(rank).toInt()
        val upperIndex = ceil(rank).toInt()

        if (lowerIndex == upperIndex) {
            return sorted[lowerIndex]
        }

        val weight = rank - lowerIndex
        return sorted[lowerIndex] + (sorted[upperIndex] - sorted[lowerIndex]) * weight
    }

    private fun List<Double>.averageOrZero(): Double {
        if (isEmpty()) {
            return 0.0
        }

        return average()
    }
}

data class ReportEvent(
    val eventTypeKey: String,
    val attributed: Boolean,
    val properties: JsonNode?,
)
