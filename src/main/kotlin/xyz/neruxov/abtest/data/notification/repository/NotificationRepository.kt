package xyz.neruxov.abtest.data.notification.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import org.springframework.transaction.annotation.Transactional
import xyz.neruxov.abtest.data.notification.dao.NotificationEntity
import xyz.neruxov.abtest.data.notification.enum.NotificationDeliveryStatus
import xyz.neruxov.abtest.data.notificationrule.enum.NotificationTriggerEvent
import java.time.Instant
import java.util.UUID

@RepositoryRestResource(exported = false)
interface NotificationRepository :
    JpaRepository<NotificationEntity, UUID>,
    JpaSpecificationExecutor<NotificationEntity> {
    @Query(
        """
        select case when count(n) > 0 then true else false end
        from NotificationEntity n
        where n.ruleId = :ruleId
          and ((:experimentId is null and n.experimentId is null) or n.experimentId = :experimentId)
          and n.triggerEvent = :triggerEvent
          and n.status = :status
          and n.createdAt >= :createdAtFrom
        """,
    )
    fun hasSentInRateLimitWindow(
        @Param("ruleId") ruleId: UUID,
        @Param("experimentId") experimentId: UUID?,
        @Param("triggerEvent") triggerEvent: NotificationTriggerEvent,
        @Param("status") status: NotificationDeliveryStatus,
        @Param("createdAtFrom") createdAtFrom: Instant,
    ): Boolean

    @Query(
        """
        select case when count(n) > 0 then true else false end
        from NotificationEntity n
        where n.triggerEvent = :triggerEvent
          and n.status = :status
          and n.createdAt >= :createdAtFrom
        """,
    )
    fun hasRecentAlert(
        @Param("triggerEvent") triggerEvent: NotificationTriggerEvent,
        @Param("status") status: NotificationDeliveryStatus,
        @Param("createdAtFrom") createdAtFrom: Instant,
    ): Boolean

    @Transactional
    @Modifying
    @Query("delete from NotificationEntity n where n.createdAt < :cutoff")
    fun deleteByCreatedAtBefore(
        @Param("cutoff") cutoff: Instant,
    ): Int
}
