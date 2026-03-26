package xyz.neruxov.abtest.data.notificationchannel.enum

import xyz.neruxov.abtest.api.model.NotificationChannelType as ApiNotificationChannelType

enum class NotificationChannelType {
    TELEGRAM,
    SLACK,
}

fun NotificationChannelType.toApiType(): ApiNotificationChannelType =
    ApiNotificationChannelType.valueOf(name)

fun ApiNotificationChannelType.toInternalType(): NotificationChannelType =
    NotificationChannelType.valueOf(value)
