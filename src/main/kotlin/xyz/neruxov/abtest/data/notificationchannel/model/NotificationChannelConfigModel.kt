package xyz.neruxov.abtest.data.notificationchannel.model

data class NotificationChannelConfigModel(
    var botToken: String? = null,
    var chatId: String? = null,
    var webhookUrl: String? = null,
)
