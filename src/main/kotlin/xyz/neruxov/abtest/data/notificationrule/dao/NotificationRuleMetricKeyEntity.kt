package xyz.neruxov.abtest.data.notificationrule.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table

@Entity
@Table(name = "notification_rule_metric_keys")
@IdClass(NotificationRuleMetricKeyId::class)
data class NotificationRuleMetricKeyEntity(
    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rule_id", nullable = false)
    val rule: NotificationRuleEntity,
    @Id
    @Column(name = "metric_key", nullable = false)
    val metricKey: String,
)
