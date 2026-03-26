package xyz.neruxov.abtest.data.eventingestbatch.model

import java.time.Instant
import java.util.UUID

data class EventIngestBatchStatsModel(
    val id: UUID? = null,
    val experimentId: UUID,
    val batchTimestamp: Instant,
    val acceptedCount: Int,
    val duplicateCount: Int,
    val rejectedCount: Int,
)
