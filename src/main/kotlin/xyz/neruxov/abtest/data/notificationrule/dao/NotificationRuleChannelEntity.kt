package xyz.neruxov.abtest.data.notificationrule.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.util.UUID

@Entity
@Table(name = "notification_rule_channels")
@IdClass(NotificationRuleChannelId::class)
data class NotificationRuleChannelEntity(
    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rule_id", nullable = false)
    val rule: NotificationRuleEntity,
    @Id
    @Column(name = "channel_id", nullable = false)
    val channelId: UUID,
)
