package xyz.neruxov.abtest.data.approvergroup.model

import java.util.UUID

data class ApproverGroupModel(
    val id: UUID? = null,
    val experimenterId: UUID,
    val minApprovals: Int,
)
