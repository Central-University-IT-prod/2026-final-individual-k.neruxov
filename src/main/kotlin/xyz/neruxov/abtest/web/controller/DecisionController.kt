package xyz.neruxov.abtest.web.controller

import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import xyz.neruxov.abtest.api.DecisionsApi
import xyz.neruxov.abtest.api.model.DecideRequest
import xyz.neruxov.abtest.api.model.DecideResponse
import xyz.neruxov.abtest.service.DecisionService
import xyz.neruxov.abtest.util.ok
import xyz.neruxov.abtest.web.security.annotation.RateLimited

@Component
class DecisionController(
    private val decisionService: DecisionService,
) : DecisionsApi {
    @RateLimited(rpm = "\${abtest.rate-limit.decide-rpm:1000}")
    override fun decide(
        decideRequest: DecideRequest,
    ): ResponseEntity<DecideResponse> =
        decisionService.decide(decideRequest).ok()
}
