package xyz.neruxov.abtest.web.security.annotation

@Target(AnnotationTarget.FUNCTION)
@Retention(AnnotationRetention.RUNTIME)
annotation class RateLimited(
    /** Requests per minute per IP. Use a literal or a Spring property placeholder like "\${abtest.rate-limit.decide-rpm}" */
    val rpm: String,
)
