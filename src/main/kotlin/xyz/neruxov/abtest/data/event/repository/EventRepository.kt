package xyz.neruxov.abtest.data.event.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import org.springframework.transaction.annotation.Transactional
import xyz.neruxov.abtest.data.event.dao.EventEntity
import java.time.Instant
import java.util.UUID

@RepositoryRestResource(exported = false)
interface EventRepository : JpaRepository<EventEntity, UUID> {
    fun findByEventId(
        eventId: UUID,
    ): EventEntity?

    fun findAllByEventIdIn(
        eventIds: Collection<UUID>,
    ): List<EventEntity>

    fun findByDecisionId(
        decisionId: UUID,
    ): List<EventEntity>

    @Query(
        value = """
            select exists(
                select 1
                from events e
                join event_types et on lower(et.key) = lower(e.event_type_key)
                where e.decision_id = :decisionId
                  and et.event_kind = 'EXPOSURE'
                  and e.timestamp >= :from
                  and e.timestamp <= :to
            )
        """,
        nativeQuery = true,
    )
    fun existsExposureForDecisionInPeriod(
        @Param("decisionId") decisionId: UUID,
        @Param("from") from: Instant,
        @Param("to") to: Instant,
    ): Boolean

    @Transactional
    @Modifying
    @Query(
        value = """
            update events e
            set attributed = true
            from event_types et
            where e.decision_id = :decisionId
              and e.attributed = false
              and e.timestamp >= :from
              and e.timestamp <= :to
              and lower(et.key) = lower(e.event_type_key)
              and et.requires_exposure = true
        """,
        nativeQuery = true,
    )
    fun markAttributedRequiresExposureEventsInPeriod(
        @Param("decisionId") decisionId: UUID,
        @Param("from") from: Instant,
        @Param("to") to: Instant,
    ): Int

    @Transactional
    @Modifying
    @Query("delete from EventEntity e where e.createdAt < :cutoff")
    fun deleteByCreatedAtBefore(
        @Param("cutoff") cutoff: Instant,
    ): Int
}
