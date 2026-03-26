package xyz.neruxov.abtest.data.decision.model

import com.fasterxml.jackson.databind.JsonNode
import java.time.Instant
import java.util.UUID

data class DecisionModel(
    val id: UUID? = null,
    val subjectId: String,
    val flagKey: String,
    val value: String,
    val experimentId: UUID? = null,
    val variantName: String? = null,
    val attributes: JsonNode? = null,
    val createdAt: Instant = Instant.now(),
)
