package xyz.neruxov.abtest.data.notification.enum

import xyz.neruxov.abtest.api.model.NotificationDeliveryStatus as ApiNotificationDeliveryStatus

enum class NotificationDeliveryStatus {
    SENT,
    FAILED,
    RATE_LIMITED,
}

fun NotificationDeliveryStatus.toApiStatus(): ApiNotificationDeliveryStatus =
    ApiNotificationDeliveryStatus.valueOf(name)

fun ApiNotificationDeliveryStatus.toInternalStatus(): NotificationDeliveryStatus =
    NotificationDeliveryStatus.valueOf(value)
