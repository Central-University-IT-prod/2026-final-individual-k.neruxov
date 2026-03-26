package xyz.neruxov.abtest.data.notificationrule.dao

import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.OneToMany
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import xyz.neruxov.abtest.data.notificationrule.model.NotificationRuleModel
import xyz.neruxov.abtest.util.model.EntityConverter
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "notification_rules")
data class NotificationRuleEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(nullable = false)
    var name: String,
    @Column(nullable = false)
    var enabled: Boolean = true,
    @Column(name = "experiment_id", nullable = true)
    var experimentId: UUID? = null,
    @Column(name = "flag_key", nullable = true)
    var flagKey: String? = null,
    @Column(name = "owner_user_id", nullable = true)
    var ownerUserId: UUID? = null,
    @Column(name = "rate_limit_seconds", nullable = false)
    var rateLimitSeconds: Long = 0,
    @Column(name = "grouping_window_seconds", nullable = false)
    var groupingWindowSeconds: Long = 0,
    @Column(name = "message_template", nullable = true)
    var messageTemplate: String? = null,
    @OneToMany(
        mappedBy = "rule",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.EAGER,
    )
    var triggers: MutableList<NotificationRuleTriggerEntity> = mutableListOf(),
    @OneToMany(
        mappedBy = "rule",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.EAGER,
    )
    var channels: MutableList<NotificationRuleChannelEntity> = mutableListOf(),
    @OneToMany(
        mappedBy = "rule",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.EAGER,
    )
    var metricKeys: MutableList<NotificationRuleMetricKeyEntity> = mutableListOf(),
    @Column(name = "created_at", nullable = false)
    var createdAt: Instant = Instant.now(),
    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now(),
) {
    @PrePersist
    fun prePersist() {
        val now = Instant.now()
        createdAt = now
        updatedAt = now
    }

    @PreUpdate
    fun preUpdate() {
        updatedAt = Instant.now()
    }

    companion object : EntityConverter<NotificationRuleModel, NotificationRuleEntity> {
        override fun NotificationRuleEntity.asModel() =
            NotificationRuleModel(
                id = id,
                name = name,
                triggerEvents = triggers.map { it.triggerEvent }.sortedBy { it.name },
                channelIds = channels.map { it.channelId }.sortedBy { it.toString() },
                enabled = enabled,
                experimentId = experimentId,
                flagKey = flagKey,
                ownerUserId = ownerUserId,
                metricKeys = metricKeys.map { it.metricKey }.sorted(),
                rateLimitSeconds = rateLimitSeconds,
                groupingWindowSeconds = groupingWindowSeconds,
                messageTemplate = messageTemplate,
                createdAt = createdAt,
                updatedAt = updatedAt,
            )

        override fun NotificationRuleModel.asEntity(): NotificationRuleEntity {
            val entity =
                NotificationRuleEntity(
                    id = id,
                    name = name,
                    enabled = enabled,
                    experimentId = experimentId,
                    flagKey = flagKey,
                    ownerUserId = ownerUserId,
                    rateLimitSeconds = rateLimitSeconds,
                    groupingWindowSeconds = groupingWindowSeconds,
                    messageTemplate = messageTemplate,
                    createdAt = createdAt,
                    updatedAt = updatedAt,
                )

            entity.triggers =
                triggerEvents
                    .map { triggerEvent ->
                        NotificationRuleTriggerEntity(
                            rule = entity,
                            triggerEvent = triggerEvent,
                        )
                    }.toMutableList()
            entity.channels =
                channelIds
                    .map { channelId ->
                        NotificationRuleChannelEntity(
                            rule = entity,
                            channelId = channelId,
                        )
                    }.toMutableList()
            entity.metricKeys =
                metricKeys
                    .map { metricKey ->
                        NotificationRuleMetricKeyEntity(
                            rule = entity,
                            metricKey = metricKey,
                        )
                    }.toMutableList()

            return entity
        }
    }
}
