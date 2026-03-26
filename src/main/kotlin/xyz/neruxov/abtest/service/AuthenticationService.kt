// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.service

import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.AuthenticationException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import xyz.neruxov.abtest.api.model.Role
import xyz.neruxov.abtest.api.model.SessionResponse
import xyz.neruxov.abtest.data.user.dao.UserEntity.Companion.asEntity
import xyz.neruxov.abtest.data.user.dao.UserEntity.Companion.asModel
import xyz.neruxov.abtest.data.user.enum.toUserRole
import xyz.neruxov.abtest.data.user.model.User
import xyz.neruxov.abtest.data.user.repository.UserRepository
import xyz.neruxov.abtest.web.exception.base.ConflictException
import java.time.Instant

@Service
class AuthenticationService(
    private val authenticationManager: AuthenticationManager,
    private val userService: UserService,
    private val userCacheService: UserCacheService,
    private val passwordEncoder: PasswordEncoder,
    private val userRepository: UserRepository,
    private val jwtService: JwtService,
) {
    fun register(
        email: String,
        password: String,
        displayName: String,
        role: Role? = null,
    ): User {
        if (userService.existsByEmail(email)) {
            throw ConflictException("User with this email already exists")
        }

        val user =
            User(
                email = email,
                password = passwordEncoder.encode(password),
                displayName = displayName,
                role = (role ?: Role.VIEWER).toUserRole(),
                createdAt = Instant.now(),
            )

        val savedUser = userRepository.save(user.asEntity()).asModel()
        savedUser.id?.let(userCacheService::evictById)
        return savedUser
    }

    fun signIn(
        email: String,
        password: String,
    ): SessionResponse {
        try {
            authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(email, password),
            )

            val user = userService.getByEmail(email)
            val accessToken = jwtService.generateAccessToken(user.id!!)

            return SessionResponse(accessToken = accessToken)
        } catch (ex: AuthenticationException) {
            throw BadCredentialsException("", ex)
        }
    }
}
