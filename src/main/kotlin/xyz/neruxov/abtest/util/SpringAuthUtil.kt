// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.util

import org.springframework.security.core.context.SecurityContextHolder
import xyz.neruxov.abtest.data.user.model.User

fun getRequestUser(): User {
    val authentication = SecurityContextHolder.getContext().authentication
    return authentication.principal as User
}
