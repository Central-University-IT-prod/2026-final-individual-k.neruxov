package xyz.neruxov.abtest.web.controller

import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import xyz.neruxov.abtest.api.NotificationsApi
import xyz.neruxov.abtest.api.model.NotificationDeliveryStatus
import xyz.neruxov.abtest.api.model.NotificationPage
import xyz.neruxov.abtest.api.model.NotificationTriggerEvent
import xyz.neruxov.abtest.service.NotificationHistoryService
import xyz.neruxov.abtest.util.ok
import xyz.neruxov.abtest.web.security.annotation.Authorized
import java.time.OffsetDateTime
import java.util.UUID

@Component
class NotificationsController(
    private val notificationHistoryService: NotificationHistoryService,
) : NotificationsApi {
    @Authorized
    override fun listNotifications(
        page: Int,
        size: Int,
        experimentId: UUID?,
        channelId: UUID?,
        ruleId: UUID?,
        triggerEvent: NotificationTriggerEvent?,
        status: NotificationDeliveryStatus?,
        from: OffsetDateTime?,
        to: OffsetDateTime?,
    ): ResponseEntity<NotificationPage> =
        notificationHistoryService
            .list(
                page = page,
                size = size,
                experimentId = experimentId,
                channelId = channelId,
                ruleId = ruleId,
                triggerEvent = triggerEvent,
                status = status,
                from = from,
                to = to,
            ).ok()
}
