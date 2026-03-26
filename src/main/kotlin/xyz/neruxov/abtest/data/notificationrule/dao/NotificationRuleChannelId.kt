package xyz.neruxov.abtest.data.notificationrule.dao

import java.io.Serializable
import java.util.UUID

data class NotificationRuleChannelId(
    val rule: UUID = UUID(0, 0),
    val channelId: UUID = UUID(0, 0),
) : Serializable
