// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.data.user.model

import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.userdetails.UserDetails
import xyz.neruxov.abtest.api.model.UserProfile
import xyz.neruxov.abtest.data.user.enum.UserRole
import xyz.neruxov.abtest.data.user.enum.toApiRole
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

data class User(
    val id: UUID? = null,
    val email: String,
    val role: UserRole,
    val displayName: String,
    val createdAt: Instant = Instant.now(),
    @get:JvmName("getPassword0")
    val password: String?,
) : UserDetails {
    override fun getAuthorities() =
        mutableSetOf(SimpleGrantedAuthority("ROLE_${role.name}"))

    override fun getPassword(): String? =
        password

    override fun getUsername(): String =
        email

    override fun isAccountNonExpired(): Boolean =
        true

    override fun isAccountNonLocked(): Boolean =
        true

    override fun isCredentialsNonExpired(): Boolean =
        true
}

fun User.toDto() =
    UserProfile(
        id = this.id!!,
        email = this.email,
        displayName = this.displayName,
        role = this.role.toApiRole(),
        createdAt = OffsetDateTime.ofInstant(this.createdAt, ZoneOffset.UTC),
    )
