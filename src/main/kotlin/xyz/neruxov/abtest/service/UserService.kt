// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.service

import org.springframework.stereotype.Service
import xyz.neruxov.abtest.api.model.Role
import xyz.neruxov.abtest.data.user.dao.UserEntity.Companion.asModel
import xyz.neruxov.abtest.data.user.enum.UserRole
import xyz.neruxov.abtest.data.user.enum.toUserRole
import xyz.neruxov.abtest.data.user.model.User
import xyz.neruxov.abtest.data.user.repository.UserRepository
import xyz.neruxov.abtest.web.exception.base.ConflictException
import xyz.neruxov.abtest.web.exception.base.InvalidBodyException
import xyz.neruxov.abtest.web.exception.base.NotFoundException
import java.util.UUID

@Service
class UserService(
    private val userRepository: UserRepository,
    private val userCacheService: UserCacheService,
) {
    fun getById(
        id: UUID,
    ): User {
        val user = userRepository.findById(id).orElseThrow { NotFoundException("User not found") }

        return user.asModel()
    }

    fun getByEmail(
        username: String,
    ): User {
        val user = userRepository.findByEmail(username).orElseThrow { NotFoundException("User not found") }

        return user.asModel()
    }

    fun existsByEmail(
        username: String,
    ) =
        userRepository.existsByEmail(username)

    fun update(
        id: UUID,
        displayName: String?,
        role: Role?,
    ): User {
        val existingUser = userRepository.findById(id).orElseThrow { NotFoundException("User not found") }
        val patchedDisplayName = displayName?.trim()

        if (patchedDisplayName != null && patchedDisplayName.isBlank()) {
            throw InvalidBodyException("displayName must not be blank")
        }

        val patchedRole = role?.toUserRole() ?: existingUser.role
        val resolvedDisplayName = patchedDisplayName ?: existingUser.displayName
        validateRoleTransition(existingUser.role, patchedRole)

        val updatedUser =
            if (existingUser.role == patchedRole && existingUser.displayName == resolvedDisplayName) {
                existingUser
            } else {
                userRepository.save(existingUser.copy(role = patchedRole, displayName = resolvedDisplayName))
            }

        updatedUser.id?.let(userCacheService::evictById)
        return updatedUser.asModel()
    }

    private fun validateRoleTransition(
        currentRole: UserRole,
        targetRole: UserRole,
    ) {
        if (currentRole == UserRole.ADMIN && targetRole != UserRole.ADMIN && userRepository.countByRole(UserRole.ADMIN) <= 1) {
            throw ConflictException("At least one admin must remain")
        }
    }
}
