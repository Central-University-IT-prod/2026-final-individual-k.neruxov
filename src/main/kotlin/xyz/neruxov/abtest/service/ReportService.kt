package xyz.neruxov.abtest.service

import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.stereotype.Service
import xyz.neruxov.abtest.api.model.DataQuality
import xyz.neruxov.abtest.api.model.ExperimentReport
import xyz.neruxov.abtest.api.model.MetricValue
import xyz.neruxov.abtest.api.model.ReportInterval
import xyz.neruxov.abtest.api.model.VariantReport
import xyz.neruxov.abtest.data.decision.repository.DecisionRepository
import xyz.neruxov.abtest.data.decision.repository.VariantEventRow
import xyz.neruxov.abtest.data.eventingestbatch.repository.EventIngestBatchStatsRepository
import xyz.neruxov.abtest.data.experiment.dao.ExperimentVariantEntity.Companion.asModel
import xyz.neruxov.abtest.data.experiment.model.ExperimentMetrics
import xyz.neruxov.abtest.data.experiment.model.resolveExperimentMetrics
import xyz.neruxov.abtest.data.experiment.repository.ExperimentRepository
import xyz.neruxov.abtest.data.experiment.repository.ExperimentVariantRepository
import xyz.neruxov.abtest.data.metric.dao.MetricEntity.Companion.asModel
import xyz.neruxov.abtest.data.metric.model.MetricModel
import xyz.neruxov.abtest.data.metric.repository.MetricRepository
import xyz.neruxov.abtest.util.TargetingRuleEvaluator
import xyz.neruxov.abtest.web.exception.base.InvalidBodyException
import xyz.neruxov.abtest.web.exception.base.NotFoundException
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID
import kotlin.math.roundToInt

@Service
class ReportService(
    private val experimentRepository: ExperimentRepository,
    private val experimentVariantRepository: ExperimentVariantRepository,
    private val metricRepository: MetricRepository,
    private val decisionRepository: DecisionRepository,
    private val eventIngestBatchStatsRepository: EventIngestBatchStatsRepository,
    private val metricComputationService: MetricComputationService,
    private val objectMapper: ObjectMapper,
) {
    fun getExperimentReport(
        experimentId: UUID,
        from: OffsetDateTime,
        to: OffsetDateTime,
        interval: ReportInterval,
        segment: String?,
    ): ExperimentReport {
        if (!from.isBefore(to)) {
            throw InvalidBodyException("from must be before to")
        }

        val experiment =
            experimentRepository
                .findById(experimentId)
                .orElseThrow {
                    NotFoundException("Experiment not found")
                }
        val metricSelection = resolveExperimentMetrics(experiment.metrics)

        val metricDefinitions =
            resolveMetricDefinitions(metricSelection)
        val variants =
            experimentVariantRepository
                .findAllByExperimentIdOrderByNameAsc(experimentId)
                .map { it.asModel() }

        val fromUtc = from.withOffsetSameInstant(ZoneOffset.UTC)
        val toUtc = to.withOffsetSameInstant(ZoneOffset.UTC)
        validatePeriodLimit(
            from = fromUtc,
            to = toUtc,
            interval = interval,
        )

        val fromInstant = fromUtc.toInstant()
        val toInstant = toUtc.toInstant()
        val variantEventRows =
            resolveVariantEventRows(
                experimentId = experimentId,
                from = fromInstant,
                to = toInstant,
                segment = segment,
            )
        val bucketStarts =
            buildBucketStarts(
                from = fromUtc,
                to = toUtc,
                interval = interval,
            )

        val variantEvents = variantEventRows.groupBy { it.getVariantName() }

        val bucketEventRows =
            variantEventRows.map { event ->
                toBucketEvent(
                    row = event,
                    interval = interval,
                )
            }

        val bucketEventsByVariant =
            bucketEventRows
                .groupBy { it.variantName }
                .mapValues { (_, events) ->
                    events
                        .groupBy { event ->
                            event.bucketStart
                        }.mapValues { (_, bucketEvents) ->
                            bucketEvents.map { it.event }
                        }
                }

        val subjectCountByVariant =
            variantEventRows
                .groupBy { it.getVariantName() }
                .mapValues { (_, events) ->
                    events
                        .asSequence()
                        .map { it.getSubjectId() }
                        .toSet()
                        .size
                        .toLong()
                }

        val totalSubjects =
            variantEventRows
                .asSequence()
                .map { it.getSubjectId() }
                .toSet()
                .size
                .toLong()

        val variantReports =
            variants.map { variant ->
                val events =
                    variantEvents[variant.name].orEmpty().map { event ->
                        ReportEvent(
                            eventTypeKey = event.getEventTypeKey(),
                            attributed = event.getAttributed(),
                            properties = event.getPropertiesJson()?.let(objectMapper::readTree),
                        )
                    }
                val eventsByBucket = bucketEventsByVariant[variant.name].orEmpty()

                VariantReport(
                    variantName = variant.name,
                    isControl = variant.isControl,
                    subjectCount = subjectCountByVariant[variant.name] ?: 0L,
                    metrics =
                        metricDefinitions.map { metric ->
                            MetricValue(
                                metricKey = metric.key,
                                metricName = metric.name,
                                isPrimary = metricSelection.isPrimary(metric.key),
                                value = metricComputationService.compute(metric, events),
                                timeSeries =
                                    metricComputationService.computeByBuckets(
                                        metric = metric,
                                        eventsByBucket = eventsByBucket,
                                        bucketStarts = bucketStarts,
                                    ),
                            )
                        },
                )
            }

        val overallEvents =
            variantEventRows.map { event ->
                ReportEvent(
                    eventTypeKey = event.getEventTypeKey(),
                    attributed = event.getAttributed(),
                    properties = event.getPropertiesJson()?.let(objectMapper::readTree),
                )
            }
        val overallEventsByBucket =
            bucketEventRows
                .groupBy { it.bucketStart }
                .mapValues { (_, bucketEvents) ->
                    bucketEvents.map { it.event }
                }
        val overallMetrics =
            metricDefinitions.map { metric ->
                MetricValue(
                    metricKey = metric.key,
                    metricName = metric.name,
                    isPrimary = metricSelection.isPrimary(metric.key),
                    value = metricComputationService.compute(metric, overallEvents),
                    timeSeries =
                        metricComputationService.computeByBuckets(
                            metric = metric,
                            eventsByBucket = overallEventsByBucket,
                            bucketStarts = bucketStarts,
                        ),
                )
            }

        val dataQuality =
            resolveDataQuality(
                experimentId = experimentId,
                from = fromInstant,
                to = toInstant,
            )

        return ExperimentReport(
            experimentId = experimentId,
            from = fromUtc,
            to = toUtc,
            interval = interval,
            totalSubjects = totalSubjects,
            overallMetrics = overallMetrics,
            variantReports = variantReports,
            dataQuality = dataQuality,
        )
    }

    private fun toBucketEvent(
        row: VariantEventRow,
        interval: ReportInterval,
    ): BucketEventRow {
        val bucketStart =
            truncateToInterval(
                timestamp = row.getEventTimestamp().atOffset(ZoneOffset.UTC),
                interval = interval,
            )

        return BucketEventRow(
            variantName = row.getVariantName(),
            bucketStart = bucketStart,
            event =
                ReportEvent(
                    eventTypeKey = row.getEventTypeKey(),
                    attributed = row.getAttributed(),
                    properties = row.getPropertiesJson()?.let(objectMapper::readTree),
                ),
        )
    }

    private fun validatePeriodLimit(
        from: OffsetDateTime,
        to: OffsetDateTime,
        interval: ReportInterval,
    ) {
        val duration = Duration.between(from, to)
        val limit =
            when (interval) {
                ReportInterval.HOUR -> MAX_HOURLY_REPORT_PERIOD
                ReportInterval.DAY -> MAX_DAILY_REPORT_PERIOD
            }

        if (duration > limit) {
            val limitText =
                when (interval) {
                    ReportInterval.HOUR -> "31 days"
                    ReportInterval.DAY -> "366 days"
                }
            throw InvalidBodyException("Report period is too large for $interval interval (max $limitText)")
        }
    }

    private data class BucketEventRow(
        val variantName: String,
        val bucketStart: OffsetDateTime,
        val event: ReportEvent,
    )

    private fun resolveVariantEventRows(
        experimentId: UUID,
        from: Instant,
        to: Instant,
        segment: String?,
    ): List<VariantEventRow> {
        val allVariantEventRows =
            decisionRepository.findVariantEvents(
                experimentId = experimentId,
                from = from,
                to = to,
            )

        val segmentDecisionIds =
            resolveSegmentDecisionIds(
                experimentId = experimentId,
                from = from,
                to = to,
                segment = segment,
            ) ?: return allVariantEventRows

        return allVariantEventRows.filter { event ->
            event.getDecisionId() in segmentDecisionIds
        }
    }

    private fun resolveSegmentDecisionIds(
        experimentId: UUID,
        from: Instant,
        to: Instant,
        segment: String?,
    ): Set<UUID>? {
        val compiledSegment = TargetingRuleEvaluator.compile(segment)
        if (!compiledSegment.hasRule) {
            return null
        }

        val candidates =
            decisionRepository
                .findSegmentCandidates(
                    experimentId = experimentId,
                    from = from,
                    to = to,
                )
        val matchedDecisionIds =
            candidates
                .asSequence()
                .filter { candidate ->
                    compiledSegment.matches(parseAttributes(candidate.getAttributesJson()))
                }.map { it.getDecisionId() }
                .toSet()

        if (matchedDecisionIds.size == candidates.size) {
            return null
        }

        return matchedDecisionIds
    }

    private fun parseAttributes(
        attributesJson: String?,
    ): Map<String, Any> {
        if (attributesJson.isNullOrBlank()) {
            return emptyMap()
        }

        return runCatching {
            objectMapper.readValue(attributesJson, object : TypeReference<Map<String, Any>>() {})
        }.getOrDefault(emptyMap())
    }

    private fun resolveDataQuality(
        experimentId: UUID,
        from: Instant,
        to: Instant,
    ): DataQuality {
        val aggregate =
            eventIngestBatchStatsRepository.aggregateByExperimentAndPeriod(
                experimentId = experimentId,
                from = from,
                to = to,
            )

        val acceptedEvents = aggregate.getAcceptedCount()
        val duplicateEvents = aggregate.getDuplicateCount()
        val rejectedEvents = aggregate.getRejectedCount()
        val total = acceptedEvents + duplicateEvents + rejectedEvents
        val healthScore =
            if (total == 0L) {
                100
            } else {
                ((acceptedEvents.toDouble() / total.toDouble()) * 100.0)
                    .roundToInt()
                    .coerceIn(0, 100)
            }

        return DataQuality(
            rejectedEvents = rejectedEvents,
            duplicateEvents = duplicateEvents,
            healthScore = healthScore,
        )
    }

    private fun buildBucketStarts(
        from: OffsetDateTime,
        to: OffsetDateTime,
        interval: ReportInterval,
    ): List<OffsetDateTime> {
        val starts = mutableListOf<OffsetDateTime>()
        var cursor =
            truncateToInterval(
                timestamp = from,
                interval = interval,
            )

        while (cursor.isBefore(to)) {
            starts += cursor
            cursor =
                incrementInterval(
                    timestamp = cursor,
                    interval = interval,
                )
        }

        return starts
    }

    private fun truncateToInterval(
        timestamp: OffsetDateTime,
        interval: ReportInterval,
    ): OffsetDateTime =
        when (interval) {
            ReportInterval.HOUR -> {
                timestamp
                    .withMinute(0)
                    .withSecond(0)
                    .withNano(0)
            }

            ReportInterval.DAY -> {
                timestamp
                    .withHour(0)
                    .withMinute(0)
                    .withSecond(0)
                    .withNano(0)
            }
        }

    private fun incrementInterval(
        timestamp: OffsetDateTime,
        interval: ReportInterval,
    ): OffsetDateTime =
        when (interval) {
            ReportInterval.HOUR -> timestamp.plusHours(1)
            ReportInterval.DAY -> timestamp.plusDays(1)
        }

    private fun resolveMetricDefinitions(
        metricSelection: ExperimentMetrics,
    ): List<MetricModel> {
        val normalizedMetricKeys = metricSelection.allMetricKeys()

        if (normalizedMetricKeys.isEmpty()) {
            return emptyList()
        }

        val metricsByKey =
            metricRepository
                .findAllByKeyIn(normalizedMetricKeys)
                .map { it.asModel() }
                .associateBy { it.key.lowercase() }

        val missing = normalizedMetricKeys.filter { it.lowercase() !in metricsByKey.keys }
        if (missing.isNotEmpty()) {
            throw NotFoundException("Metrics not found: ${missing.joinToString(", ")}")
        }

        return normalizedMetricKeys.map { metricsByKey[it.lowercase()]!! }
    }

    companion object {
        private val MAX_HOURLY_REPORT_PERIOD: Duration = Duration.ofDays(31)
        private val MAX_DAILY_REPORT_PERIOD: Duration = Duration.ofDays(366)
    }
}
