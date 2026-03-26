package xyz.neruxov.abtest.web.controller

import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import xyz.neruxov.abtest.api.ParticipationPolicyApi
import xyz.neruxov.abtest.api.model.ParticipationPolicy
import xyz.neruxov.abtest.api.model.SetParticipationPolicyRequest
import xyz.neruxov.abtest.service.ParticipationPolicyService
import xyz.neruxov.abtest.util.ok
import xyz.neruxov.abtest.web.security.annotation.Authorized
import xyz.neruxov.abtest.web.security.annotation.IsAdmin

@Component
class ParticipationPolicyController(
    private val participationPolicyService: ParticipationPolicyService,
) : ParticipationPolicyApi {
    @Authorized
    override fun getParticipationPolicy(): ResponseEntity<ParticipationPolicy> =
        participationPolicyService.get().ok()

    @IsAdmin
    override fun setParticipationPolicy(
        setParticipationPolicyRequest: SetParticipationPolicyRequest,
    ): ResponseEntity<ParticipationPolicy> =
        participationPolicyService.set(setParticipationPolicyRequest).ok()
}
