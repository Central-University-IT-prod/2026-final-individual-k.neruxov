package xyz.neruxov.abtest.data.notificationrule.model

import xyz.neruxov.abtest.api.model.NotificationRule
import xyz.neruxov.abtest.data.notificationrule.enum.NotificationTriggerEvent
import xyz.neruxov.abtest.data.notificationrule.enum.toApiTriggerEvent
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

data class NotificationRuleModel(
    val id: UUID? = null,
    val name: String,
    val triggerEvents: List<NotificationTriggerEvent>,
    val channelIds: List<UUID>,
    val enabled: Boolean = true,
    val experimentId: UUID? = null,
    val flagKey: String? = null,
    val ownerUserId: UUID? = null,
    val metricKeys: List<String> = emptyList(),
    val rateLimitSeconds: Long = 0,
    val groupingWindowSeconds: Long = 0,
    val messageTemplate: String? = null,
    val createdAt: Instant = Instant.now(),
    val updatedAt: Instant = Instant.now(),
)

fun NotificationRuleModel.toDto() =
    NotificationRule(
        id = this.id!!,
        name = this.name,
        triggerEvents = this.triggerEvents.map { it.toApiTriggerEvent() },
        channelIds = this.channelIds,
        enabled = this.enabled,
        createdAt = OffsetDateTime.ofInstant(this.createdAt, ZoneOffset.UTC),
        updatedAt = OffsetDateTime.ofInstant(this.updatedAt, ZoneOffset.UTC),
        experimentId = this.experimentId,
        flagKey = this.flagKey,
        ownerUserId = this.ownerUserId,
        metricKeys = this.metricKeys.takeIf { it.isNotEmpty() },
        rateLimitSeconds = this.rateLimitSeconds,
        groupingWindowSeconds = this.groupingWindowSeconds,
        messageTemplate = this.messageTemplate,
    )
