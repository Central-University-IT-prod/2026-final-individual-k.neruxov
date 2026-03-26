package xyz.neruxov.abtest.web.controller

import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import xyz.neruxov.abtest.api.NotificationChannelsApi
import xyz.neruxov.abtest.api.model.CreateNotificationChannelRequest
import xyz.neruxov.abtest.api.model.NotificationChannel
import xyz.neruxov.abtest.api.model.NotificationChannelPage
import xyz.neruxov.abtest.api.model.UpdateNotificationChannelRequest
import xyz.neruxov.abtest.service.NotificationChannelService
import xyz.neruxov.abtest.util.created
import xyz.neruxov.abtest.util.noContent
import xyz.neruxov.abtest.util.ok
import xyz.neruxov.abtest.web.security.annotation.Authorized
import xyz.neruxov.abtest.web.security.annotation.IsAdmin
import java.util.UUID

@Component
class NotificationChannelsController(
    private val notificationChannelService: NotificationChannelService,
) : NotificationChannelsApi {
    @Authorized
    override fun listNotificationChannels(
        page: Int,
        size: Int,
    ): ResponseEntity<NotificationChannelPage> =
        notificationChannelService.list(page = page, size = size).ok()

    @IsAdmin
    override fun createNotificationChannel(
        createNotificationChannelRequest: CreateNotificationChannelRequest,
    ): ResponseEntity<NotificationChannel> =
        notificationChannelService.create(createNotificationChannelRequest).created()

    @Authorized
    override fun getNotificationChannel(
        channelId: UUID,
    ): ResponseEntity<NotificationChannel> =
        notificationChannelService.getById(channelId).ok()

    @IsAdmin
    override fun updateNotificationChannel(
        channelId: UUID,
        updateNotificationChannelRequest: UpdateNotificationChannelRequest,
    ): ResponseEntity<NotificationChannel> =
        notificationChannelService
            .update(
                channelId = channelId,
                request = updateNotificationChannelRequest,
            ).ok()

    @IsAdmin
    override fun deleteNotificationChannel(
        channelId: UUID,
    ): ResponseEntity<Unit> =
        notificationChannelService.delete(channelId).noContent()
}
