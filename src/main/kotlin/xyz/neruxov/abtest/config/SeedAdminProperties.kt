package xyz.neruxov.abtest.config

import org.springframework.boot.context.properties.ConfigurationProperties
import org.springframework.stereotype.Component

@Component
@ConfigurationProperties(prefix = "abtest.seed-admin")
class SeedAdminProperties {
    var enabled: Boolean = true
    var email: String = "user@example.com"
    var password: String = "lotty_rules123"
    var displayName: String = "Lotty the Admin"
}
