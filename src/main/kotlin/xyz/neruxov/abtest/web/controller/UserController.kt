// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.web.controller

import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import xyz.neruxov.abtest.api.UsersApi
import xyz.neruxov.abtest.api.model.CreateUserRequest
import xyz.neruxov.abtest.api.model.UpdateUserRequest
import xyz.neruxov.abtest.api.model.UserProfile
import xyz.neruxov.abtest.data.user.model.toDto
import xyz.neruxov.abtest.service.AuthenticationService
import xyz.neruxov.abtest.service.UserService
import xyz.neruxov.abtest.util.created
import xyz.neruxov.abtest.util.getRequestUser
import xyz.neruxov.abtest.util.ok
import xyz.neruxov.abtest.web.security.annotation.Authorized
import xyz.neruxov.abtest.web.security.annotation.IsAdmin
import java.util.UUID

@Component
class UserController(
    private val authenticationService: AuthenticationService,
    private val userService: UserService,
) : UsersApi {
    @IsAdmin
    override fun createUser(
        createUserRequest: CreateUserRequest,
    ): ResponseEntity<UserProfile> =
        authenticationService
            .register(
                email = createUserRequest.email,
                password = createUserRequest.password,
                displayName = createUserRequest.displayName,
                role = createUserRequest.role,
            ).toDto()
            .created()

    @Authorized
    override fun getMyUser() =
        getRequestUser().toDto().ok()

    @IsAdmin
    override fun updateUser(
        userId: UUID,
        updateUserRequest: UpdateUserRequest,
    ): ResponseEntity<UserProfile> =
        userService
            .update(
                id = userId,
                displayName = updateUserRequest.displayName,
                role = updateUserRequest.role,
            ).toDto()
            .ok()
}
