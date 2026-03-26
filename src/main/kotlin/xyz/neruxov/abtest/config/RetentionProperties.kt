package xyz.neruxov.abtest.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Component

@Component
@ConfigurationProperties(prefix = "abtest.retention")
class RetentionProperties {
    var cleanupIntervalMs: Long = 3_600_000
    var eventsDays: Long = 400
    var eventIngestBatchStatsDays: Long = 400
    var notificationsDays: Long = 90
}
