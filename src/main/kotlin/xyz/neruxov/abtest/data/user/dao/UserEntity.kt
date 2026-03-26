// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.data.user.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.Table
import xyz.neruxov.abtest.data.user.enum.UserRole
import xyz.neruxov.abtest.data.user.model.User
import xyz.neruxov.abtest.util.model.EntityConverter
import java.time.Instant
import java.util.UUID

@Entity
@Table(name = "users")
data class UserEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(unique = true)
    val email: String,
    @Enumerated(EnumType.STRING)
    val role: UserRole,
    @Column(name = "display_name", nullable = false)
    val displayName: String,
    @Column(name = "created_at", nullable = false)
    val createdAt: Instant,
    @Column(nullable = true)
    val password: String?,
) {
    companion object : EntityConverter<User, UserEntity> {
        override fun UserEntity.asModel() =
            User(id, email, role, displayName, createdAt, password)

        override fun User.asEntity() =
            UserEntity(id, email, role, displayName, createdAt, password)
    }
}
