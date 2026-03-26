package xyz.neruxov.abtest.service

import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import xyz.neruxov.abtest.api.model.NotificationDeliveryStatus
import xyz.neruxov.abtest.api.model.NotificationPage
import xyz.neruxov.abtest.api.model.NotificationTriggerEvent
import xyz.neruxov.abtest.data.notification.dao.NotificationEntity.Companion.asModel
import xyz.neruxov.abtest.data.notification.enum.toInternalStatus
import xyz.neruxov.abtest.data.notification.model.toDto
import xyz.neruxov.abtest.data.notification.repository.NotificationRepository
import xyz.neruxov.abtest.data.notification.repository.NotificationSpecifications
import xyz.neruxov.abtest.data.notificationrule.enum.toInternalTriggerEvent
import xyz.neruxov.abtest.web.exception.base.InvalidBodyException
import java.time.OffsetDateTime
import java.util.UUID

@Service
class NotificationHistoryService(
    private val notificationRepository: NotificationRepository,
) {
    fun list(
        page: Int,
        size: Int,
        experimentId: UUID?,
        channelId: UUID?,
        ruleId: UUID?,
        triggerEvent: NotificationTriggerEvent?,
        status: NotificationDeliveryStatus?,
        from: OffsetDateTime?,
        to: OffsetDateTime?,
    ): NotificationPage {
        if (from != null && to != null && !from.isBefore(to)) {
            throw InvalidBodyException("from must be earlier than to")
        }

        val pageable = PageRequest.of(page, size)
        val filters =
            NotificationSpecifications
                .hasExperimentId(experimentId)
                .and(NotificationSpecifications.hasChannelId(channelId))
                .and(NotificationSpecifications.hasRuleId(ruleId))
                .and(NotificationSpecifications.hasTriggerEvent(triggerEvent?.toInternalTriggerEvent()))
                .and(NotificationSpecifications.hasStatus(status?.toInternalStatus()))
                .and(NotificationSpecifications.createdAtFrom(from?.toInstant()))
                .and(NotificationSpecifications.createdAtTo(to?.toInstant()))

        val notificationsPage = notificationRepository.findAll(filters, pageable)

        return NotificationPage(
            content = notificationsPage.content.map { it.asModel().toDto() },
            page = page,
            propertySize = size,
            totalElements = notificationsPage.totalElements,
            totalPages = notificationsPage.totalPages,
            hasNext = notificationsPage.hasNext(),
        )
    }
}
