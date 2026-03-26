package xyz.neruxov.abtest.service

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import io.micrometer.core.instrument.Counter
import io.micrometer.core.instrument.DistributionSummary
import io.micrometer.core.instrument.MeterRegistry
import org.slf4j.LoggerFactory
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import xyz.neruxov.abtest.api.model.EventError
import xyz.neruxov.abtest.api.model.EventItem
import xyz.neruxov.abtest.api.model.IngestEventsRequest
import xyz.neruxov.abtest.api.model.IngestEventsResponse
import xyz.neruxov.abtest.config.NotificationProperties
import xyz.neruxov.abtest.config.RateLimitProperties
import xyz.neruxov.abtest.data.decision.repository.DecisionRepository
import xyz.neruxov.abtest.data.event.dao.EventEntity.Companion.asEntity
import xyz.neruxov.abtest.data.event.exception.EventValidationException
import xyz.neruxov.abtest.data.event.model.EventModel
import xyz.neruxov.abtest.data.event.repository.EventRepository
import xyz.neruxov.abtest.data.eventingestbatch.dao.EventIngestBatchStatsEntity.Companion.asEntity
import xyz.neruxov.abtest.data.eventingestbatch.model.EventIngestBatchStatsModel
import xyz.neruxov.abtest.data.eventingestbatch.repository.EventIngestBatchStatsRepository
import xyz.neruxov.abtest.data.eventtype.enum.EventFieldType
import xyz.neruxov.abtest.data.eventtype.enum.EventTypeKind
import xyz.neruxov.abtest.data.eventtype.enum.EventTypeStatus
import xyz.neruxov.abtest.data.eventtype.model.EventTypeModel
import xyz.neruxov.abtest.data.notification.enum.NotificationDeliveryStatus
import xyz.neruxov.abtest.data.notification.repository.NotificationRepository
import xyz.neruxov.abtest.data.notificationrule.enum.NotificationTriggerEvent
import xyz.neruxov.abtest.web.exception.base.InvalidBodyException
import java.time.Duration
import java.time.Instant
import java.util.UUID

@Service
class EventService(
    private val eventRepository: EventRepository,
    private val decisionRepository: DecisionRepository,
    private val eventIngestBatchStatsRepository: EventIngestBatchStatsRepository,
    private val eventTypeCacheService: EventTypeCacheService,
    private val notificationRepository: NotificationRepository,
    private val notificationService: NotificationService,
    private val notificationProperties: NotificationProperties,
    private val rateLimitProperties: RateLimitProperties,
    private val objectMapper: ObjectMapper,
    meterRegistry: MeterRegistry,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    init {
        require(notificationProperties.highRejectionRateThreshold in 0.0..1.0) {
            "abtest.notifications.high-rejection-rate-threshold must be between 0 and 1"
        }
        require(notificationProperties.highRejectionRateRateLimitSeconds >= 0) {
            "abtest.notifications.high-rejection-rate-rate-limit-seconds must be >= 0"
        }
    }

    private val acceptedEventsCounter: Counter =
        Counter
            .builder("abtest.events.accepted")
            .description("Accepted events")
            .register(meterRegistry)
    private val duplicateEventsCounter: Counter =
        Counter
            .builder("abtest.events.duplicates")
            .description("Duplicate events rejected")
            .register(meterRegistry)
    private val rejectedEventsCounter: Counter =
        Counter
            .builder("abtest.events.rejected")
            .description("Invalid rejected events")
            .register(meterRegistry)
    private val eventBatchSizeSummary: DistributionSummary =
        DistributionSummary
            .builder("abtest.events.batch.size")
            .description("Batch ingestion size")
            .register(meterRegistry)

    fun ingest(
        request: IngestEventsRequest,
    ): IngestEventsResponse {
        val normalizedEvents = validateAndNormalizeEvents(request.events)
        if (normalizedEvents.size > rateLimitProperties.eventsMaxBatchSize) {
            throw InvalidBodyException(
                "Too many events in batch: ${normalizedEvents.size}, max ${rateLimitProperties.eventsMaxBatchSize}",
            )
        }

        val startedAtNanos = System.nanoTime()
        eventBatchSizeSummary.record(normalizedEvents.size.toDouble())
        var accepted = 0
        var duplicates = 0
        var rejected = 0
        val errors = mutableListOf<EventError>()
        val persistedInBatch = mutableSetOf<UUID>()
        val batchTimestamp = Instant.now()
        val batchStatsByExperiment = mutableMapOf<UUID, BatchStatsAccumulator>()
        val existingEventIds =
            eventRepository
                .findAllByEventIdIn(normalizedEvents.map { it.eventId }.toSet())
                .mapTo(mutableSetOf()) { it.eventId }
        val eventTypesByKey = eventTypeCacheService.findAllByKeys(normalizedEvents.map { it.eventTypeKey })
        val requestedDecisionIds = normalizedEvents.map { it.decisionId }.toSet()
        val decisionToExperimentId =
            decisionRepository
                .findAllById(requestedDecisionIds)
                .associate { decision -> checkNotNull(decision.id) to decision.experimentId }
        val unknownDecisionIds = requestedDecisionIds - decisionToExperimentId.keys

        normalizedEvents.forEachIndexed { index, item ->
            val eventTimestamp = item.timestamp.toInstant()
            val experimentId = decisionToExperimentId[item.decisionId]
            if (item.decisionId in unknownDecisionIds) {
                rejected++
                batchStatsByExperiment.increment(experimentId = experimentId, rejected = 1)
                errors +=
                    EventError(
                        index = index,
                        message = "Unknown decisionId '${item.decisionId}'",
                        eventId = item.eventId,
                    )
                return@forEachIndexed
            }

            if (item.eventId in persistedInBatch || item.eventId in existingEventIds) {
                duplicates++
                batchStatsByExperiment.increment(experimentId = experimentId, duplicate = 1)
                return@forEachIndexed
            }

            try {
                val eventType =
                    resolveEventType(
                        key = item.eventTypeKey,
                        eventTypesByKey = eventTypesByKey,
                    )
                validateRequiredFields(item, eventType)

                val attributed =
                    when {
                        eventType.eventKind == EventTypeKind.EXPOSURE -> {
                            true
                        }

                        eventType.requiresExposure -> {
                            hasExposureForDecision(
                                decisionId = item.decisionId,
                                eventTimestamp = eventTimestamp,
                            )
                        }

                        else -> {
                            true
                        }
                    }

                persistEvent(item, eventType, attributed)

                if (eventType.eventKind == EventTypeKind.EXPOSURE) {
                    attributePendingEvents(
                        decisionId = item.decisionId,
                        exposureTimestamp = eventTimestamp,
                    )
                }

                accepted++
                batchStatsByExperiment.increment(experimentId = experimentId, accepted = 1)
                persistedInBatch += item.eventId
            } catch (e: EventValidationException) {
                rejected++
                batchStatsByExperiment.increment(experimentId = experimentId, rejected = 1)
                errors +=
                    EventError(
                        index = index,
                        message = e.message ?: "Event validation failed",
                        eventId = item.eventId,
                    )
            } catch (_: DataIntegrityViolationException) {
                duplicates++
                batchStatsByExperiment.increment(experimentId = experimentId, duplicate = 1)
            } catch (e: Exception) {
                rejected++
                batchStatsByExperiment.increment(experimentId = experimentId, rejected = 1)
                logger
                    .atWarn()
                    .setCause(e)
                    .setMessage("event_item_failed")
                    .addKeyValue("event_id", item.eventId)
                    .addKeyValue("decision_id", item.decisionId)
                    .addKeyValue("event_type_key", item.eventTypeKey)
                    .addKeyValue("index", index)
                    .log()
                errors +=
                    EventError(
                        index = index,
                        message = e.message ?: "Event could not be persisted",
                        eventId = item.eventId,
                    )
            }
        }

        if (batchStatsByExperiment.isNotEmpty()) {
            eventIngestBatchStatsRepository.saveAll(
                batchStatsByExperiment.map { (experimentId, stats) ->
                    EventIngestBatchStatsModel(
                        experimentId = experimentId,
                        batchTimestamp = batchTimestamp,
                        acceptedCount = stats.accepted,
                        duplicateCount = stats.duplicates,
                        rejectedCount = stats.rejected,
                    ).asEntity()
                },
            )
        }

        acceptedEventsCounter.increment(accepted.toDouble())
        duplicateEventsCounter.increment(duplicates.toDouble())
        rejectedEventsCounter.increment(rejected.toDouble())
        checkAndDispatchHighRejectionRateAlert(
            totalCount = normalizedEvents.size,
            rejectedCount = rejected,
        )

        logger
            .atDebug()
            .setMessage("events_batch_ingested")
            .addKeyValue("batch_size", normalizedEvents.size)
            .addKeyValue("accepted", accepted)
            .addKeyValue("duplicates", duplicates)
            .addKeyValue("rejected", rejected)
            .addKeyValue("duration_ms", (System.nanoTime() - startedAtNanos) / 1_000_000)
            .log()

        return IngestEventsResponse(
            accepted = accepted,
            duplicates = duplicates,
            rejected = rejected,
            errors = errors.takeIf { it.isNotEmpty() },
        )
    }

    private fun checkAndDispatchHighRejectionRateAlert(
        totalCount: Int,
        rejectedCount: Int,
    ) {
        if (totalCount <= 0 || rejectedCount <= 0) {
            return
        }

        val rejectionRate = rejectedCount.toDouble() / totalCount.toDouble()
        if (rejectionRate <= notificationProperties.highRejectionRateThreshold) {
            return
        }

        if (notificationProperties.highRejectionRateRateLimitSeconds > 0) {
            val windowStart = Instant.now().minusSeconds(notificationProperties.highRejectionRateRateLimitSeconds)
            if (
                notificationRepository.hasRecentAlert(
                    triggerEvent = NotificationTriggerEvent.HIGH_REJECTION_RATE,
                    status = NotificationDeliveryStatus.SENT,
                    createdAtFrom = windowStart,
                )
            ) {
                logger
                    .atDebug()
                    .setMessage("high_rejection_alert_rate_limited")
                    .addKeyValue("rejection_rate", rejectionRate)
                    .addKeyValue("threshold", notificationProperties.highRejectionRateThreshold)
                    .addKeyValue("rate_limit_seconds", notificationProperties.highRejectionRateRateLimitSeconds)
                    .log()
                return
            }
        }

        notificationService.dispatch(
            triggerEvent = NotificationTriggerEvent.HIGH_REJECTION_RATE,
            context =
                mapOf(
                    "rejectedCount" to rejectedCount,
                    "totalCount" to totalCount,
                    "rejectionRate" to rejectionRate,
                    "status" to "HIGH_REJECTION_RATE",
                    "triggeredAt" to Instant.now().toString(),
                ),
        )

        logger
            .atWarn()
            .setMessage("high_rejection_rate_detected")
            .addKeyValue("rejected_count", rejectedCount)
            .addKeyValue("total_count", totalCount)
            .addKeyValue("rejection_rate", rejectionRate)
            .addKeyValue("threshold", notificationProperties.highRejectionRateThreshold)
            .log()
    }

    private fun resolveEventType(
        key: String,
        eventTypesByKey: Map<String, EventTypeModel>,
    ): EventTypeModel {
        val normalizedKey = key.trim().lowercase()
        val eventType =
            eventTypesByKey[normalizedKey]
                ?: throw EventValidationException("Unknown eventTypeKey '$normalizedKey'")

        if (eventType.status == EventTypeStatus.ARCHIVED) {
            throw EventValidationException("Archived eventTypeKey '$normalizedKey'")
        }

        return eventType
    }

    private fun validateAndNormalizeEvents(
        events: List<EventItem>,
    ): List<EventItem> {
        val rawEvents: List<Any?> = events
        return rawEvents.mapIndexed { index, rawValue ->
            rawValue as? EventItem
                ?: throw InvalidBodyException(
                    "events[$index] must be an object",
                )
        }
    }

    private fun hasExposureForDecision(
        decisionId: UUID,
        eventTimestamp: Instant,
    ): Boolean {
        val from = eventTimestamp.minus(ATTRIBUTION_PERIOD)
        val to = eventTimestamp.plus(ATTRIBUTION_PERIOD)
        return eventRepository.existsExposureForDecisionInPeriod(
            decisionId = decisionId,
            from = from,
            to = to,
        )
    }

    private fun attributePendingEvents(
        decisionId: UUID,
        exposureTimestamp: Instant,
    ) {
        val from = exposureTimestamp.minus(ATTRIBUTION_PERIOD)
        val to = exposureTimestamp.plus(ATTRIBUTION_PERIOD)
        eventRepository.markAttributedRequiresExposureEventsInPeriod(
            decisionId = decisionId,
            from = from,
            to = to,
        )
    }

    private fun validateRequiredFields(
        item: EventItem,
        eventType: EventTypeModel,
    ) {
        val properties = item.properties.orEmpty()

        eventType.requiredFields.forEach { field ->
            val value =
                properties[field.name]
                    ?: throw EventValidationException(
                        "Missing required field '${field.name}' (expected ${field.fieldType.name})",
                    )

            val matchesType =
                when (field.fieldType) {
                    EventFieldType.STRING -> value is String
                    EventFieldType.NUMBER -> value is Number
                    EventFieldType.BOOLEAN -> value is Boolean
                }

            if (!matchesType) {
                throw EventValidationException(
                    "Invalid type for field '${field.name}', expected ${field.fieldType.name}",
                )
            }
        }
    }

    private fun persistEvent(
        item: EventItem,
        eventType: EventTypeModel,
        attributed: Boolean,
    ) {
        val properties = item.properties?.let { objectMapper.convertValue(it, JsonNode::class.java) }
        eventRepository.save(
            EventModel(
                eventId = item.eventId,
                eventTypeKey = eventType.key,
                decisionId = item.decisionId,
                subjectId = null,
                timestamp = item.timestamp.toInstant(),
                properties = properties,
                attributed = attributed,
            ).asEntity(),
        )
    }

    private fun MutableMap<UUID, BatchStatsAccumulator>.increment(
        experimentId: UUID?,
        accepted: Int = 0,
        duplicate: Int = 0,
        rejected: Int = 0,
    ) {
        if (experimentId == null) {
            return
        }

        val stats = getOrPut(experimentId) { BatchStatsAccumulator() }
        stats.accepted += accepted
        stats.duplicates += duplicate
        stats.rejected += rejected
    }

    private data class BatchStatsAccumulator(
        var accepted: Int = 0,
        var duplicates: Int = 0,
        var rejected: Int = 0,
    )

    companion object {
        private val ATTRIBUTION_PERIOD: Duration = Duration.ofDays(7)
    }
}
