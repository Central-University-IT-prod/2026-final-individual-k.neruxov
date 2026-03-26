package xyz.neruxov.abtest.service

import org.slf4j.LoggerFactory
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.EventListener
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import xyz.neruxov.abtest.config.SeedAdminProperties
import xyz.neruxov.abtest.data.user.dao.UserEntity
import xyz.neruxov.abtest.data.user.enum.UserRole
import xyz.neruxov.abtest.data.user.repository.UserRepository
import java.time.Instant

@Service
class AdminSeedService(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val seedAdminProperties: SeedAdminProperties,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @EventListener(ApplicationReadyEvent::class)
    @Transactional
    fun ensureDefaultAdmin() {
        if (!seedAdminProperties.enabled) {
            return
        }

        val email = seedAdminProperties.email.trim()
        val rawPassword = seedAdminProperties.password
        val displayName = seedAdminProperties.displayName.trim().ifEmpty { "Lotty the Admin" }

        if (email.isEmpty() || rawPassword.isEmpty()) {
            logger
                .atWarn()
                .setMessage("seed_admin_skipped")
                .addKeyValue("reason", "empty_credentials")
                .log()
            return
        }

        if (userRepository.existsByRole(UserRole.ADMIN)) {
            return
        }

        val encodedPassword = passwordEncoder.encode(rawPassword)
        val existingUser = userRepository.findByEmail(email).orElse(null)
        if (existingUser != null) {
            userRepository.save(
                existingUser.copy(
                    role = UserRole.ADMIN,
                    displayName = displayName,
                    password = encodedPassword,
                ),
            )
            logger
                .atInfo()
                .setMessage("seed_admin_promoted")
                .addKeyValue("email", email)
                .log()
            return
        }

        userRepository.save(
            UserEntity(
                email = email,
                role = UserRole.ADMIN,
                displayName = displayName,
                createdAt = Instant.now(),
                password = encodedPassword,
            ),
        )
        logger
            .atInfo()
            .setMessage("seed_admin_created")
            .addKeyValue("email", email)
            .log()
    }
}
