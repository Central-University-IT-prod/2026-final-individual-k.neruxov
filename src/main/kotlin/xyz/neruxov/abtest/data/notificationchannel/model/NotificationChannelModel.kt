package xyz.neruxov.abtest.data.notificationchannel.model

import xyz.neruxov.abtest.api.model.NotificationChannel
import xyz.neruxov.abtest.data.notificationchannel.enum.NotificationChannelType
import xyz.neruxov.abtest.data.notificationchannel.enum.toApiType
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

data class NotificationChannelModel(
    val id: UUID? = null,
    val name: String,
    val channelType: NotificationChannelType,
    val config: NotificationChannelConfigModel,
    val enabled: Boolean = true,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now(),
)

fun NotificationChannelModel.toDto() =
    NotificationChannel(
        id = this.id!!,
        name = this.name,
        channelType = this.channelType.toApiType(),
        enabled = this.enabled,
        createdAt = OffsetDateTime.ofInstant(this.createdAt, ZoneOffset.UTC),
        updatedAt = OffsetDateTime.ofInstant(this.updatedAt, ZoneOffset.UTC),
    )
