package xyz.neruxov.abtest.web.security

import jakarta.annotation.PostConstruct
import org.springframework.context.EmbeddedValueResolverAware
import org.springframework.http.server.PathContainer
import org.springframework.stereotype.Component
import org.springframework.util.StringValueResolver
import org.springframework.web.servlet.mvc.method.RequestMappingInfo
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping
import org.springframework.web.util.pattern.PathPattern
import xyz.neruxov.abtest.web.security.annotation.Authorized
import xyz.neruxov.abtest.web.security.annotation.IsAdmin
import xyz.neruxov.abtest.web.security.annotation.IsApproverOrAdmin
import xyz.neruxov.abtest.web.security.annotation.IsExperimenterOrAdmin
import xyz.neruxov.abtest.web.security.annotation.RateLimited
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.jvm.kotlinFunction

@Component
class EndpointMetadataRegistry(
    private val requestMappingHandlerMapping: RequestMappingHandlerMapping,
) : EmbeddedValueResolverAware {
    private lateinit var resolver: StringValueResolver

    private val authEndpoints = mutableListOf<EndpointKey>()
    private val rateLimits = mutableListOf<EndpointRateLimit>()

    private val authAnnotations =
        listOf(
            Authorized::class,
            IsAdmin::class,
            IsApproverOrAdmin::class,
            IsExperimenterOrAdmin::class,
        )

    override fun setEmbeddedValueResolver(
        resolver: StringValueResolver,
    ) {
        this.resolver = resolver
    }

    @PostConstruct
    fun scan() {
        for ((info, handlerMethod) in requestMappingHandlerMapping.handlerMethods) {
            val method = handlerMethod.method.kotlinFunction ?: continue
            val routes = info.routes() ?: continue

            if (authAnnotations.any { method.annotations.any { a -> it.isInstance(a) } }) {
                routes.forEach { authEndpoints += it }
            }

            method.findAnnotation<RateLimited>()?.let { annotation ->
                val rpm = resolver.resolveStringValue(annotation.rpm)!!.toLong()
                routes.forEach { rateLimits += EndpointRateLimit(it, rpm) }
            }
        }
    }

    fun requiresAuth(
        method: String,
        path: String,
    ): Boolean {
        val pathContainer = PathContainer.parsePath(path)
        return authEndpoints.any { it.matches(method, pathContainer) }
    }

    fun findRateLimit(
        method: String,
        path: String,
    ): Long? {
        val pathContainer = PathContainer.parsePath(path)
        return rateLimits.firstOrNull { it.key.matches(method, pathContainer) }?.rpm
    }

    private fun RequestMappingInfo.routes(): List<EndpointKey>? {
        val patterns = pathPatternsCondition?.patterns ?: return null
        val methods = methodsCondition.methods
        return patterns.flatMap { pattern -> methods.map { EndpointKey(pattern, it.name) } }
    }

    private data class EndpointKey(
        val pattern: PathPattern,
        val method: String,
    ) {
        fun matches(
            method: String,
            path: PathContainer,
        ): Boolean =
            this.method == method && pattern.matches(path)
    }

    private data class EndpointRateLimit(
        val key: EndpointKey,
        val rpm: Long,
    )
}
