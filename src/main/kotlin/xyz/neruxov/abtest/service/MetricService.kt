package xyz.neruxov.abtest.service

import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import xyz.neruxov.abtest.api.model.CreateMetricRequest
import xyz.neruxov.abtest.api.model.Metric
import xyz.neruxov.abtest.api.model.MetricAggregationOptions
import xyz.neruxov.abtest.api.model.MetricPage
import xyz.neruxov.abtest.api.model.MetricStatus
import xyz.neruxov.abtest.api.model.UpdateMetricRequest
import xyz.neruxov.abtest.data.eventtype.enum.EventTypeStatus
import xyz.neruxov.abtest.data.eventtype.repository.EventTypeRepository
import xyz.neruxov.abtest.data.experiment.enum.ExperimentStatus
import xyz.neruxov.abtest.data.experiment.repository.ExperimentMetricRepository
import xyz.neruxov.abtest.data.metric.dao.MetricEntity.Companion.asEntity
import xyz.neruxov.abtest.data.metric.dao.MetricEntity.Companion.asModel
import xyz.neruxov.abtest.data.metric.enum.toInternalAggregation
import xyz.neruxov.abtest.data.metric.enum.toInternalStatus
import xyz.neruxov.abtest.data.metric.model.MetricAggregationOptionsModel
import xyz.neruxov.abtest.data.metric.model.MetricModel
import xyz.neruxov.abtest.data.metric.model.toDto
import xyz.neruxov.abtest.data.metric.repository.MetricRepository
import xyz.neruxov.abtest.web.exception.base.ConflictException
import xyz.neruxov.abtest.web.exception.base.InvalidBodyException
import xyz.neruxov.abtest.web.exception.base.NotFoundException
import xyz.neruxov.abtest.data.metric.enum.MetricAggregation as InternalMetricAggregation
import xyz.neruxov.abtest.data.metric.enum.MetricStatus as InternalMetricStatus

@Service
class MetricService(
    private val metricRepository: MetricRepository,
    private val experimentMetricRepository: ExperimentMetricRepository,
    private val eventTypeRepository: EventTypeRepository,
) {
    fun create(
        request: CreateMetricRequest,
    ): Metric {
        val key = request.key.trim()
        if (key.isEmpty()) {
            throw InvalidBodyException("key must not be blank")
        }

        val name = request.name.trim()
        if (name.isEmpty()) {
            throw InvalidBodyException("name must not be blank")
        }

        if (metricRepository.existsByKeyIgnoreCase(key)) {
            throw ConflictException("Metric with key '$key' already exists")
        }

        val eventTypeKey = request.eventTypeKey.trim()
        if (eventTypeKey.isEmpty()) {
            throw InvalidBodyException("eventTypeKey must not be blank")
        }

        if (!isActiveEventType(eventTypeKey)) {
            throw InvalidBodyException("eventTypeKey must reference an existing active event type")
        }

        val aggregation = request.aggregation.toInternalAggregation()
        val options = normalizeAggregationOptions(request.aggregationOptions)

        validateAggregationRequirements(
            aggregation = aggregation,
            fieldName = options.fieldName,
            percentileValue = options.percentileValue,
            denominatorEventTypeKey = options.denominatorEventTypeKey,
        )

        if (options.denominatorEventTypeKey != null && !isActiveEventType(options.denominatorEventTypeKey)) {
            throw InvalidBodyException("denominatorEventTypeKey must reference an existing active event type")
        }

        val entity =
            MetricModel(
                key = key,
                name = name,
                description = request.description?.trim()?.takeIf { it.isNotEmpty() },
                status = InternalMetricStatus.ACTIVE,
                aggregation = aggregation,
                eventTypeKey = eventTypeKey,
                aggregationOptions = options.payload,
            ).asEntity()

        return try {
            metricRepository.save(entity).asModel().toDto(::deserializeAggregationOptions)
        } catch (_: DataIntegrityViolationException) {
            throw ConflictException("Metric with key '$key' already exists")
        }
    }

    fun list(
        page: Int,
        size: Int,
        status: MetricStatus?,
    ): MetricPage {
        val pageable = PageRequest.of(page, size)
        val metricPage =
            status?.let {
                metricRepository.findAllByStatus(it.toInternalStatus(), pageable)
            } ?: metricRepository.findAll(pageable)

        return MetricPage(
            content = metricPage.content.map { it.asModel().toDto(::deserializeAggregationOptions) },
            page = page,
            propertySize = size,
            totalElements = metricPage.totalElements,
            totalPages = metricPage.totalPages,
            hasNext = metricPage.hasNext(),
        )
    }

    fun getByKey(
        metricKey: String,
    ): Metric {
        val metric =
            metricRepository.findByKeyIgnoreCase(metricKey.trim())
                ?: throw NotFoundException("Metric not found")

        return metric.asModel().toDto(::deserializeAggregationOptions)
    }

    fun patch(
        metricKey: String,
        request: UpdateMetricRequest,
    ): Metric {
        val metric =
            metricRepository.findByKeyIgnoreCase(metricKey.trim())
                ?: throw NotFoundException("Metric not found")

        metric.apply {
            name = request.name?.trim()?.also {
                if (it.isEmpty()) {
                    throw InvalidBodyException("name must not be blank")
                }
            } ?: name

            description =
                if (request.description != null) {
                    request.description.trim().takeIf { it.isNotEmpty() }
                } else {
                    description
                }
        }

        return metricRepository.save(metric).asModel().toDto(::deserializeAggregationOptions)
    }

    fun archive(
        metricKey: String,
    ): Metric {
        val metric =
            metricRepository.findByKeyIgnoreCase(metricKey.trim())
                ?: throw NotFoundException("Metric not found")

        if (metric.status == InternalMetricStatus.ARCHIVED) {
            throw ConflictException("Metric is already archived")
        }

        if (isReferencedByActiveExperiment(metric.key)) {
            throw ConflictException("Metric is referenced by active experiments")
        }

        metric.status = InternalMetricStatus.ARCHIVED
        return metricRepository.save(metric).asModel().toDto(::deserializeAggregationOptions)
    }

    private fun isActiveEventType(
        eventTypeKey: String,
    ): Boolean {
        val eventType = eventTypeRepository.findByKeyIgnoreCase(eventTypeKey) ?: return false
        return eventType.status == EventTypeStatus.ACTIVE
    }

    private fun validateAggregationRequirements(
        aggregation: InternalMetricAggregation,
        fieldName: String?,
        percentileValue: Double?,
        denominatorEventTypeKey: String?,
    ) {
        if (aggregation in FIELD_BASED_AGGREGATIONS && fieldName == null) {
            throw InvalidBodyException("fieldName is required for ${aggregation.name} aggregation")
        }

        if (aggregation == InternalMetricAggregation.PERCENTILE && percentileValue == null) {
            throw InvalidBodyException("percentileValue is required for PERCENTILE aggregation")
        }

        if (aggregation == InternalMetricAggregation.RATIO && denominatorEventTypeKey == null) {
            throw InvalidBodyException("denominatorEventTypeKey is required for RATIO aggregation")
        }
    }

    private fun normalizeAggregationOptions(
        options: MetricAggregationOptions?,
    ): ParsedAggregationOptions {
        if (options == null) {
            return ParsedAggregationOptions(
                payload = null,
                fieldName = null,
                percentileValue = null,
                denominatorEventTypeKey = null,
            )
        }

        val payload = toAggregationOptionsModel(options)
        val fieldName = parseOptionalString(payload.fieldName, "fieldName")
        val denominatorEventTypeKey = parseOptionalString(payload.denominatorEventTypeKey, "denominatorEventTypeKey")
        val percentileValue = parseOptionalDouble(payload.percentileValue, "percentileValue")

        payload.fieldName = fieldName
        payload.denominatorEventTypeKey = denominatorEventTypeKey
        payload.percentileValue = percentileValue

        return ParsedAggregationOptions(
            payload = payload.takeIf(::hasAggregationOptions),
            fieldName = fieldName,
            percentileValue = percentileValue,
            denominatorEventTypeKey = denominatorEventTypeKey,
        )
    }

    private fun toAggregationOptionsModel(
        options: MetricAggregationOptions,
    ): MetricAggregationOptionsModel =
        MetricAggregationOptionsModel(
            fieldName = options.fieldName,
            percentileValue = options.percentileValue,
            denominatorEventTypeKey = options.denominatorEventTypeKey,
        )

    private fun parseOptionalString(
        value: String?,
        fieldName: String,
    ): String? {
        if (value == null) {
            return null
        }

        val normalized = value.trim()
        if (normalized.isEmpty()) {
            throw InvalidBodyException("$fieldName must not be blank")
        }

        return normalized
    }

    private fun parseOptionalDouble(
        value: Double?,
        fieldName: String,
    ): Double? {
        if (value != null && !value.isFinite()) {
            throw InvalidBodyException("$fieldName must be a finite number")
        }

        return value
    }

    private fun hasAggregationOptions(
        options: MetricAggregationOptionsModel,
    ): Boolean =
        options.fieldName != null ||
            options.percentileValue != null ||
            options.denominatorEventTypeKey != null

    private fun deserializeAggregationOptions(
        options: MetricAggregationOptionsModel?,
    ): MetricAggregationOptions? {
        if (options == null) {
            return null
        }

        return MetricAggregationOptions(
            fieldName = options.fieldName,
            percentileValue = options.percentileValue,
            denominatorEventTypeKey = options.denominatorEventTypeKey,
        )
    }

    private fun isReferencedByActiveExperiment(
        metricKey: String,
    ): Boolean {
        val normalizedMetricKey = metricKey.trim()
        return experimentMetricRepository.existsMetricReferenceInStatuses(
            metricKey = normalizedMetricKey,
            statuses = BLOCKING_EXPERIMENT_STATUSES.map { status -> status.name },
        )
    }

    companion object {
        private val FIELD_BASED_AGGREGATIONS =
            setOf(
                InternalMetricAggregation.SUM,
                InternalMetricAggregation.AVERAGE,
                InternalMetricAggregation.PERCENTILE,
            )

        private val BLOCKING_EXPERIMENT_STATUSES =
            setOf(
                ExperimentStatus.DRAFT,
                ExperimentStatus.IN_REVIEW,
                ExperimentStatus.APPROVED,
                ExperimentStatus.RUNNING,
                ExperimentStatus.PAUSED,
                ExperimentStatus.REJECTED,
            )
    }
}

private data class ParsedAggregationOptions(
    val payload: MetricAggregationOptionsModel?,
    val fieldName: String?,
    val percentileValue: Double?,
    val denominatorEventTypeKey: String?,
)
