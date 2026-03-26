package xyz.neruxov.abtest.data.approvergroup.model

import java.util.UUID

data class ApproverGroupMemberModel(
    val id: UUID? = null,
    val groupId: UUID,
    val approverId: UUID,
)
