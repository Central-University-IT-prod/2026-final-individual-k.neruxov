package xyz.neruxov.abtest.notification

import org.springframework.stereotype.Component
import xyz.neruxov.abtest.data.notificationchannel.enum.NotificationChannelType

@Component
class NotificationSenderRegistry(
    senders: List<NotificationSender>,
) {
    private val senderByType: Map<NotificationChannelType, NotificationSender> =
        senders.associateBy { it.channelType }

    fun getByType(
        channelType: NotificationChannelType,
    ): NotificationSender =
        senderByType[channelType] ?: error("Notification sender for type '$channelType' is not configured")
}
