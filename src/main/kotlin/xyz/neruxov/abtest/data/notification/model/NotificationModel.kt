package xyz.neruxov.abtest.data.notification.model

import xyz.neruxov.abtest.api.model.Notification
import xyz.neruxov.abtest.data.notification.enum.NotificationDeliveryStatus
import xyz.neruxov.abtest.data.notification.enum.toApiStatus
import xyz.neruxov.abtest.data.notificationchannel.enum.NotificationChannelType
import xyz.neruxov.abtest.data.notificationchannel.enum.toApiType
import xyz.neruxov.abtest.data.notificationrule.enum.NotificationTriggerEvent
import xyz.neruxov.abtest.data.notificationrule.enum.toApiTriggerEvent
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

data class NotificationModel(
    val id: UUID? = null,
    val ruleId: UUID,
    val channelId: UUID,
    val channelType: NotificationChannelType,
    val triggerEvent: NotificationTriggerEvent,
    val experimentId: UUID? = null,
    val experimentName: String? = null,
    val message: String,
    val status: NotificationDeliveryStatus,
    val errorDetails: String? = null,
    val createdAt: Instant = Instant.now(),
)

fun NotificationModel.toDto() =
    Notification(
        id = this.id!!,
        ruleId = this.ruleId,
        channelId = this.channelId,
        channelType = this.channelType.toApiType(),
        triggerEvent = this.triggerEvent.toApiTriggerEvent(),
        message = this.message,
        status = this.status.toApiStatus(),
        createdAt = OffsetDateTime.ofInstant(this.createdAt, ZoneOffset.UTC),
        experimentId = this.experimentId,
        experimentName = this.experimentName,
        errorDetails = this.errorDetails,
    )
