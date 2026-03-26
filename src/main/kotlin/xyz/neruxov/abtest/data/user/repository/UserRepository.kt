// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.data.user.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.user.dao.UserEntity
import xyz.neruxov.abtest.data.user.enum.UserRole
import java.util.Optional
import java.util.UUID

@RepositoryRestResource(exported = false)
interface UserRepository : JpaRepository<UserEntity, UUID> {
    fun findByEmail(
        username: String,
    ): Optional<UserEntity>

    fun existsByEmail(
        username: String,
    ): Boolean

    fun existsByRole(
        role: UserRole,
    ): Boolean

    fun countByRole(
        role: UserRole,
    ): Long
}
