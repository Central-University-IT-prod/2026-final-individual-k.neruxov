package xyz.neruxov.abtest.data.notificationrule.dao

import xyz.neruxov.abtest.data.notificationrule.enum.NotificationTriggerEvent
import java.io.Serializable
import java.util.UUID

data class NotificationRuleTriggerId(
    val rule: UUID = UUID(0, 0),
    val triggerEvent: NotificationTriggerEvent = NotificationTriggerEvent.EXPERIMENT_STARTED,
) : Serializable
