package xyz.neruxov.abtest.data.eventtype.model

import xyz.neruxov.abtest.api.model.EventType
import xyz.neruxov.abtest.data.eventtype.enum.EventTypeKind
import xyz.neruxov.abtest.data.eventtype.enum.EventTypeStatus
import xyz.neruxov.abtest.data.eventtype.enum.toApiKind
import xyz.neruxov.abtest.data.eventtype.enum.toApiStatus
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

data class EventTypeModel(
    val id: UUID? = null,
    val key: String,
    val name: String,
    val eventKind: EventTypeKind,
    val description: String?,
    val status: EventTypeStatus,
    val requiredFields: List<EventTypeFieldModel> = emptyList(),
    val requiresExposure: Boolean,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now(),
)

fun EventTypeModel.toDto() =
    EventType(
        id = id!!,
        key = key,
        name = name,
        eventKind = eventKind.toApiKind(),
        description = description,
        status = status.toApiStatus(),
        requiredFields = requiredFields.map { it.toDto() },
        requiresExposure = requiresExposure,
        createdAt = OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC),
        updatedAt = OffsetDateTime.ofInstant(updatedAt, ZoneOffset.UTC),
    )
