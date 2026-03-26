package xyz.neruxov.abtest.data.eventingestbatch.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.Table
import xyz.neruxov.abtest.data.eventingestbatch.model.EventIngestBatchStatsModel
import xyz.neruxov.abtest.util.model.EntityConverter
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "event_ingest_batch_stats")
data class EventIngestBatchStatsEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(name = "experiment_id", nullable = false)
    val experimentId: UUID,
    @Column(name = "batch_timestamp", nullable = false)
    val batchTimestamp: Instant,
    @Column(name = "accepted_count", nullable = false)
    val acceptedCount: Int,
    @Column(name = "duplicate_count", nullable = false)
    val duplicateCount: Int,
    @Column(name = "rejected_count", nullable = false)
    val rejectedCount: Int,
) {
    companion object : EntityConverter<EventIngestBatchStatsModel, EventIngestBatchStatsEntity> {
        override fun EventIngestBatchStatsEntity.asModel() =
            EventIngestBatchStatsModel(
                id = id,
                experimentId = experimentId,
                batchTimestamp = batchTimestamp,
                acceptedCount = acceptedCount,
                duplicateCount = duplicateCount,
                rejectedCount = rejectedCount,
            )

        override fun EventIngestBatchStatsModel.asEntity() =
            EventIngestBatchStatsEntity(
                id = id,
                experimentId = experimentId,
                batchTimestamp = batchTimestamp,
                acceptedCount = acceptedCount,
                duplicateCount = duplicateCount,
                rejectedCount = rejectedCount,
            )
    }
}
