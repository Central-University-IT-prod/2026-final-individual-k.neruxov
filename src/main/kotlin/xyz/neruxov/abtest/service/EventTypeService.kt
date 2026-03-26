package xyz.neruxov.abtest.service

import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import xyz.neruxov.abtest.api.model.CreateEventTypeRequest
import xyz.neruxov.abtest.api.model.EventFieldDefinition
import xyz.neruxov.abtest.api.model.EventType
import xyz.neruxov.abtest.api.model.EventTypePage
import xyz.neruxov.abtest.api.model.EventTypeStatus
import xyz.neruxov.abtest.api.model.UpdateEventTypeRequest
import xyz.neruxov.abtest.data.eventtype.dao.EventTypeEntity.Companion.asEntity
import xyz.neruxov.abtest.data.eventtype.dao.EventTypeEntity.Companion.asModel
import xyz.neruxov.abtest.data.eventtype.dao.EventTypeFieldEntity.Companion.asEntity
import xyz.neruxov.abtest.data.eventtype.enum.EventTypeKind
import xyz.neruxov.abtest.data.eventtype.enum.toInternalFieldType
import xyz.neruxov.abtest.data.eventtype.enum.toInternalKind
import xyz.neruxov.abtest.data.eventtype.enum.toInternalStatus
import xyz.neruxov.abtest.data.eventtype.model.EventTypeFieldModel
import xyz.neruxov.abtest.data.eventtype.model.EventTypeModel
import xyz.neruxov.abtest.data.eventtype.model.toDto
import xyz.neruxov.abtest.data.eventtype.repository.EventTypeRepository
import xyz.neruxov.abtest.data.metric.repository.MetricRepository
import xyz.neruxov.abtest.web.exception.base.ConflictException
import xyz.neruxov.abtest.web.exception.base.InvalidBodyException
import xyz.neruxov.abtest.web.exception.base.NotFoundException
import xyz.neruxov.abtest.data.eventtype.enum.EventTypeStatus as InternalEventTypeStatus

@Service
class EventTypeService(
    private val eventTypeRepository: EventTypeRepository,
    private val metricRepository: MetricRepository,
    private val eventTypeCacheService: EventTypeCacheService,
) {
    fun create(
        request: CreateEventTypeRequest,
    ): EventType {
        val key = request.key.trim()
        if (key.isEmpty()) {
            throw InvalidBodyException("key must not be blank")
        }

        val name = request.name.trim()
        if (name.isEmpty()) {
            throw InvalidBodyException("name must not be blank")
        }

        if (eventTypeRepository.existsByKeyIgnoreCase(key)) {
            throw ConflictException("Event type with key '$key' already exists")
        }

        val eventKind = request.eventKind.toInternalKind()
        if (eventKind == EventTypeKind.EXPOSURE && request.requiresExposure) {
            throw InvalidBodyException("EXPOSURE event type must have requiresExposure = false")
        }

        val requiredFields = normalizeRequiredFields(request.requiredFields)

        val entity =
            EventTypeModel(
                key = key,
                name = name,
                eventKind = eventKind,
                description = request.description?.trim()?.takeIf { it.isNotEmpty() },
                status = InternalEventTypeStatus.ACTIVE,
                requiredFields = requiredFields,
                requiresExposure = request.requiresExposure,
            ).asEntity()

        val created =
            try {
                eventTypeRepository.save(entity).asModel()
            } catch (_: DataIntegrityViolationException) {
                throw ConflictException("Event type with key '$key' already exists")
            }

        eventTypeCacheService.evictAll()
        return created.toDto()
    }

    fun list(
        page: Int,
        size: Int,
        status: EventTypeStatus?,
    ): EventTypePage {
        val pageable = PageRequest.of(page, size)
        val eventTypesPage =
            status?.let {
                eventTypeRepository.findAllByStatus(it.toInternalStatus(), pageable)
            } ?: eventTypeRepository.findAll(pageable)

        return EventTypePage(
            content = eventTypesPage.content.map { it.asModel().toDto() },
            page = page,
            propertySize = size,
            totalElements = eventTypesPage.totalElements,
            totalPages = eventTypesPage.totalPages,
            hasNext = eventTypesPage.hasNext(),
        )
    }

    fun getByKey(
        eventTypeKey: String,
    ): EventType {
        val eventType =
            eventTypeCacheService.findByKey(eventTypeKey.trim())
                ?: throw NotFoundException("Event type not found")

        return eventType.toDto()
    }

    fun patch(
        eventTypeKey: String,
        request: UpdateEventTypeRequest,
    ): EventType {
        val eventType =
            eventTypeRepository.findByKeyIgnoreCase(eventTypeKey.trim())
                ?: throw NotFoundException("Event type not found")

        eventType.apply {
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

            eventKind = request.eventKind?.toInternalKind() ?: eventKind

            requiredFields = request.requiredFields
                ?.let(::normalizeRequiredFields)
                ?.map { it.asEntity() }
                ?.toMutableList()
                ?: requiredFields

            requiresExposure = request.requiresExposure ?: requiresExposure
        }

        if (eventType.eventKind == EventTypeKind.EXPOSURE && eventType.requiresExposure) {
            throw InvalidBodyException("EXPOSURE event type must have requiresExposure = false")
        }

        val updated = eventTypeRepository.save(eventType).asModel()
        eventTypeCacheService.evictAll()
        return updated.toDto()
    }

    fun archive(
        eventTypeKey: String,
    ): EventType {
        val eventType =
            eventTypeRepository.findByKeyIgnoreCase(eventTypeKey.trim())
                ?: throw NotFoundException("Event type not found")

        if (eventType.status == InternalEventTypeStatus.ARCHIVED) {
            throw ConflictException("Event type is already archived")
        }

        if (isReferencedByActiveMetric(eventType.key)) {
            throw ConflictException("Event type is referenced by active metrics")
        }

        eventType.status = InternalEventTypeStatus.ARCHIVED
        val archived = eventTypeRepository.save(eventType).asModel()
        eventTypeCacheService.evictAll()
        return archived.toDto()
    }

    private fun isReferencedByActiveMetric(
        eventTypeKey: String,
    ): Boolean =
        metricRepository.existsActiveReferenceToEventTypeKey(eventTypeKey.trim())

    private fun normalizeRequiredFields(
        requiredFields: List<EventFieldDefinition>?,
    ): List<EventTypeFieldModel> {
        val normalized =
            requiredFields.orEmpty().map { field ->
                val name = field.name.trim()
                if (name.isEmpty()) {
                    throw InvalidBodyException("requiredFields name must not be blank")
                }

                EventTypeFieldModel(
                    name = name,
                    fieldType = field.fieldType.toInternalFieldType(),
                )
            }

        if (normalized.map { it.name.lowercase() }.distinct().size != normalized.size) {
            throw InvalidBodyException("requiredFields names must be unique")
        }

        return normalized
    }
}
