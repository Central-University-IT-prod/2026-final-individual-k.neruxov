package xyz.neruxov.abtest.notification.impl

import org.springframework.http.MediaType
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import xyz.neruxov.abtest.data.notificationchannel.enum.NotificationChannelType
import xyz.neruxov.abtest.data.notificationchannel.model.NotificationChannelModel
import xyz.neruxov.abtest.notification.NotificationSender

@Component
class SlackNotificationSender(
    restClientBuilder: RestClient.Builder,
) : NotificationSender {
    private val restClient = restClientBuilder.build()

    override val channelType: NotificationChannelType = NotificationChannelType.SLACK

    override fun send(
        channel: NotificationChannelModel,
        message: String,
    ) {
        val webhookUrl = channel.config.webhookUrl!!.trim()

        try {
            restClient
                .post()
                .uri(webhookUrl)
                .contentType(MediaType.APPLICATION_JSON)
                .body(SlackWebhookMessage(text = message))
                .retrieve()
                .toBodilessEntity()
        } catch (ex: RestClientException) {
            throw RuntimeException("Slack sender failed", ex)
        }
    }
}

private data class SlackWebhookMessage(
    val text: String,
)
