package xyz.neruxov.abtest.web.security

import com.github.benmanes.caffeine.cache.Caffeine
import io.github.bucket4j.Bandwidth
import io.github.bucket4j.BucketConfiguration
import io.github.bucket4j.caffeine.Bucket4jCaffeine
import io.github.bucket4j.caffeine.CaffeineProxyManager
import io.micrometer.core.instrument.Counter
import io.micrometer.core.instrument.MeterRegistry
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import xyz.neruxov.abtest.web.response.StatusResponse
import xyz.neruxov.abtest.web.response.sendResponse
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

@Component
class RateLimitFilter(
    private val endpointMetadataRegistry: EndpointMetadataRegistry,
    private val meterRegistry: MeterRegistry,
) : OncePerRequestFilter() {
    @Volatile
    private var proxyManager: CaffeineProxyManager<String> = newProxyManager()

    private val configs = ConcurrentHashMap<Long, BucketConfiguration>()
    private val rejectedCounters = ConcurrentHashMap<String, Counter>()

    fun resetBuckets() {
        proxyManager = newProxyManager()
    }

    private fun newProxyManager(): CaffeineProxyManager<String> =
        Bucket4jCaffeine
            .builderFor<String>(
                Caffeine
                    .newBuilder()
                    .maximumSize(100_000),
            ).build()

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        val rpm = endpointMetadataRegistry.findRateLimit(request.method, request.requestURI)

        if (rpm == null) {
            filterChain.doFilter(request, response)
            return
        }

        val ip = clientIp(request)
        val bucketKey = "${request.requestURI}:$ip"
        val config = configs.computeIfAbsent(rpm) { buildConfig(it) }

        val bucket = proxyManager.builder().build(bucketKey) { config }
        val probe = bucket.tryConsumeAndReturnRemaining(1)

        if (probe.isConsumed) {
            filterChain.doFilter(request, response)
            return
        }

        val retryAfterSeconds = Duration.ofNanos(probe.nanosToWaitForRefill).toSeconds() + 1
        val counter =
            rejectedCounters.computeIfAbsent(request.requestURI) {
                Counter
                    .builder("abtest.rate_limit.rejected")
                    .tag("path", it)
                    .register(meterRegistry)
            }

        counter.increment()
        response.setHeader("Retry-After", retryAfterSeconds.toString())
        response.sendResponse(StatusResponse.Error("Too many requests", 429))
    }

    private fun buildConfig(
        rpm: Long,
    ): BucketConfiguration =
        BucketConfiguration
            .builder()
            .addLimit(
                Bandwidth
                    .builder()
                    .capacity(rpm)
                    .refillGreedy(rpm, Duration.ofMinutes(1))
                    .build(),
            ).build()

    private fun clientIp(
        request: HttpServletRequest,
    ): String =
        request
            .getHeader("X-Forwarded-For")
            ?.split(",")
            ?.firstOrNull()
            ?.trim()
            ?: request.getHeader("X-Real-IP")
            ?: request.remoteAddr
}
