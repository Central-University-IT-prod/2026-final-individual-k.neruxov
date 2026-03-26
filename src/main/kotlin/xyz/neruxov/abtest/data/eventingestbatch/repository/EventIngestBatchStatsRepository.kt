package xyz.neruxov.abtest.data.eventingestbatch.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import org.springframework.transaction.annotation.Transactional
import xyz.neruxov.abtest.data.eventingestbatch.dao.EventIngestBatchStatsEntity
import java.time.Instant
import java.util.UUID

@RepositoryRestResource(exported = false)
interface EventIngestBatchStatsRepository : JpaRepository<EventIngestBatchStatsEntity, UUID> {
    @Query(
        value = """
            select
                coalesce(sum(accepted_count), 0) as acceptedCount,
                coalesce(sum(duplicate_count), 0) as duplicateCount,
                coalesce(sum(rejected_count), 0) as rejectedCount
            from event_ingest_batch_stats
            where experiment_id = :experimentId
              and batch_timestamp >= :from
              and batch_timestamp < :to
        """,
        nativeQuery = true,
    )
    fun aggregateByExperimentAndPeriod(
        @Param("experimentId") experimentId: UUID,
        @Param("from") from: Instant,
        @Param("to") to: Instant,
    ): EventIngestBatchAggregateRow

    @Transactional
    @Modifying
    @Query("delete from EventIngestBatchStatsEntity s where s.batchTimestamp < :cutoff")
    fun deleteByBatchTimestampBefore(
        @Param("cutoff") cutoff: Instant,
    ): Int
}

interface EventIngestBatchAggregateRow {
    fun getAcceptedCount(): Long

    fun getDuplicateCount(): Long

    fun getRejectedCount(): Long
}
