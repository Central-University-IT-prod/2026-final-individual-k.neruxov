package xyz.neruxov.abtest.web.controller

import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Component
import xyz.neruxov.abtest.api.ApproverGroupsApi
import xyz.neruxov.abtest.api.model.ApproverGroup
import xyz.neruxov.abtest.api.model.SetApproverGroupRequest
import xyz.neruxov.abtest.service.ApproverGroupService
import xyz.neruxov.abtest.util.ok
import xyz.neruxov.abtest.web.security.annotation.IsAdmin
import java.util.UUID

@Component
class ApproverGroupController(
    private val approverGroupService: ApproverGroupService,
) : ApproverGroupsApi {
    @IsAdmin
    override fun getApproverGroup(
        experimenterId: UUID,
    ): ResponseEntity<ApproverGroup> =
        approverGroupService.get(experimenterId).ok()

    @IsAdmin
    override fun setApproverGroup(
        experimenterId: UUID,
        setApproverGroupRequest: SetApproverGroupRequest,
    ): ResponseEntity<ApproverGroup> =
        approverGroupService.upsert(experimenterId, setApproverGroupRequest).ok()
}
