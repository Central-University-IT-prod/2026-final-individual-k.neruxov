// Файл взят из темплейта команды Хорошо.

package xyz.neruxov.abtest.web.security

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import xyz.neruxov.abtest.service.JwtService
import xyz.neruxov.abtest.service.UserCacheService
import xyz.neruxov.abtest.web.response.StatusResponse
import xyz.neruxov.abtest.web.response.sendResponse

@Component
class SecurityPrincipalFilter(
    private val userCacheService: UserCacheService,
    private val jwtService: JwtService,
    private val endpointMetadataRegistry: EndpointMetadataRegistry,
) : OncePerRequestFilter() {
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        runCatching {
            val token = extractTokenFromRequest(request)

            if (token != null && jwtService.validateToken(token)) {
                val userId = jwtService.getUserIdFromToken(token)
                val user = userCacheService.getById(userId)

                val authentication = UsernamePasswordAuthenticationToken(user, null, user.authorities)
                SecurityContextHolder.getContext().authentication = authentication
            }

            if (endpointMetadataRegistry.requiresAuth(request.method, request.requestURI)) {
                val authentication = SecurityContextHolder.getContext().authentication
                if (authentication == null || !authentication.isAuthenticated) {
                    response.sendResponse(StatusResponse.Error("Unauthorized", 401))
                    return
                }
            }
        }.onFailure { e ->
            e.printStackTrace()
            response.sendResponse(StatusResponse.Error("Invalid credentials", 401))
        }.onSuccess {
            filterChain.doFilter(request, response)
        }
    }

    private fun extractTokenFromRequest(
        request: HttpServletRequest,
    ): String? {
        val bearerToken = request.getHeader("Authorization")
        return if (bearerToken != null && bearerToken.startsWith("Bearer ")) {
            bearerToken.substring(7)
        } else {
            null
        }
    }
}
