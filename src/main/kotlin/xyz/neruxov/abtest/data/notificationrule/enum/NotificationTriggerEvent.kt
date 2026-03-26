package xyz.neruxov.abtest.data.notificationrule.enum

import xyz.neruxov.abtest.api.model.NotificationTriggerEvent as ApiNotificationTriggerEvent

enum class NotificationTriggerEvent {
    EXPERIMENT_STARTED,
    EXPERIMENT_PAUSED,
    EXPERIMENT_RESUMED,
    EXPERIMENT_COMPLETED,
    EXPERIMENT_ARCHIVED,
    EXPERIMENT_SUBMITTED_FOR_REVIEW,
    EXPERIMENT_APPROVED,
    EXPERIMENT_REJECTED,
    EXPERIMENT_CHANGES_REQUESTED,
    GUARDRAIL_TRIGGERED,
    HIGH_REJECTION_RATE,
}

fun NotificationTriggerEvent.toApiTriggerEvent(): ApiNotificationTriggerEvent =
    ApiNotificationTriggerEvent.valueOf(name)

fun ApiNotificationTriggerEvent.toInternalTriggerEvent(): NotificationTriggerEvent =
    NotificationTriggerEvent.valueOf(value)
