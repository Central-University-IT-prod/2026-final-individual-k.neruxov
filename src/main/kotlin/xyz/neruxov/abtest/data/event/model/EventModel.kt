package xyz.neruxov.abtest.data.event.model

import com.fasterxml.jackson.databind.JsonNode
import java.time.Instant
import java.util.UUID

data class EventModel(
    val id: UUID? = null,
    val eventId: UUID,
    val eventTypeKey: String,
    val decisionId: UUID,
    val subjectId: String? = null,
    val timestamp: Instant,
    val properties: JsonNode? = null,
    val attributed: Boolean = false,
    val createdAt: Instant = Instant.now(),
)
