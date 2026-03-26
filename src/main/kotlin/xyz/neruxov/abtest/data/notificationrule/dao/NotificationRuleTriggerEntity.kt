package xyz.neruxov.abtest.data.notificationrule.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import xyz.neruxov.abtest.data.notificationrule.enum.NotificationTriggerEvent

@Entity
@Table(name = "notification_rule_triggers")
@IdClass(NotificationRuleTriggerId::class)
data class NotificationRuleTriggerEntity(
    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rule_id", nullable = false)
    val rule: NotificationRuleEntity,
    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_event", nullable = false)
    val triggerEvent: NotificationTriggerEvent,
)
