package xyz.neruxov.abtest.notification.impl

import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import xyz.neruxov.abtest.data.notificationchannel.enum.NotificationChannelType
import xyz.neruxov.abtest.data.notificationchannel.model.NotificationChannelModel
import xyz.neruxov.abtest.notification.NotificationSender

@Component
class TelegramNotificationSender(
    restClientBuilder: RestClient.Builder,
) : NotificationSender {
    private val restClient = restClientBuilder.build()

    override val channelType: NotificationChannelType = NotificationChannelType.TELEGRAM

    override fun send(
        channel: NotificationChannelModel,
        message: String,
    ) {
        val botToken = channel.config.botToken!!.trim()
        val chatId = channel.config.chatId!!.trim()

        val uri = "https://api.telegram.org/bot$botToken/sendMessage"

        try {
            restClient
                .post()
                .uri(uri)
                .contentType(MediaType.APPLICATION_JSON)
                .body(
                    mapOf(
                        "chat_id" to chatId,
                        "text" to message,
                    ),
                ).retrieve()
                .toBodilessEntity()
        } catch (ex: RestClientException) {
            throw RuntimeException("Telegram sender failed", ex)
        }
    }
}
