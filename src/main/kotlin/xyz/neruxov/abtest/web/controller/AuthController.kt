// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.web.controller

import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import xyz.neruxov.abtest.api.AuthApi
import xyz.neruxov.abtest.api.model.CreateSessionRequest
import xyz.neruxov.abtest.api.model.SessionResponse
import xyz.neruxov.abtest.service.AuthenticationService
import xyz.neruxov.abtest.util.created

@Component
class AuthController(
    private val authenticationService: AuthenticationService,
) : AuthApi {
    override fun createSession(
        createSessionRequest: CreateSessionRequest,
    ): ResponseEntity<SessionResponse> =
        authenticationService
            .signIn(
                email = createSessionRequest.email,
                password = createSessionRequest.password,
            ).created()
}
