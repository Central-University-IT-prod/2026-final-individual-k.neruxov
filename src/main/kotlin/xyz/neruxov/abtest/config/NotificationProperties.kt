package xyz.neruxov.abtest.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Component

@Component
@ConfigurationProperties(prefix = "abtest.notifications")
class NotificationProperties {
    var groupingFlushIntervalMs: Long = 10_000
    var highRejectionRateThreshold: Double = 0.2
    var highRejectionRateRateLimitSeconds: Long = 300
}
