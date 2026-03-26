package xyz.neruxov.abtest.event

import xyz.neruxov.abtest.data.notificationrule.enum.NotificationTriggerEvent
import java.util.UUID

data class ExperimentLifecycleNotificationEvent(
    val triggerEvent: NotificationTriggerEvent,
    val experimentId: UUID,
    val flagKey: String,
    val ownerUserId: UUID,
    val experimentName: String,
    val status: String,
)
