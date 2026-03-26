package xyz.neruxov.abtest.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Component

@Component
@ConfigurationProperties(prefix = "abtest.rate-limit")
class RateLimitProperties {
    var decideMaxFlags: Int = 100

    var eventsMaxBatchSize: Int = 1000
}
