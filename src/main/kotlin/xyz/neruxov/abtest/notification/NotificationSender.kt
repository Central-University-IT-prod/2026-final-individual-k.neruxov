package xyz.neruxov.abtest.notification

import xyz.neruxov.abtest.data.notificationchannel.enum.NotificationChannelType
import xyz.neruxov.abtest.data.notificationchannel.model.NotificationChannelModel

interface NotificationSender {
    val channelType: NotificationChannelType

    fun send(
        channel: NotificationChannelModel,
        message: String,
    )
}
