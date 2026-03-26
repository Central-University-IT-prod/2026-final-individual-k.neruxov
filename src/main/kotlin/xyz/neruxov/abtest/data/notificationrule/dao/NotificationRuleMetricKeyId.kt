package xyz.neruxov.abtest.data.notificationrule.dao

import java.io.Serializable
import java.util.UUID

data class NotificationRuleMetricKeyId(
    val rule: UUID = UUID(0, 0),
    val metricKey: String = "",
) : Serializable
