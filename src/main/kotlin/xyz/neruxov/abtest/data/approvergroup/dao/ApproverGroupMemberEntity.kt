package xyz.neruxov.abtest.data.approvergroup.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.Table
import xyz.neruxov.abtest.data.approvergroup.model.ApproverGroupMemberModel
import xyz.neruxov.abtest.util.model.EntityConverter
import java.util.UUID

@Entity
@Table(name = "approver_group_members")
data class ApproverGroupMemberEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(name = "group_id", nullable = false)
    val groupId: UUID,
    @Column(name = "approver_id", nullable = false)
    val approverId: UUID,
) {
    companion object : EntityConverter<ApproverGroupMemberModel, ApproverGroupMemberEntity> {
        override fun ApproverGroupMemberEntity.asModel() =
            ApproverGroupMemberModel(
                id = id,
                groupId = groupId,
                approverId = approverId,
            )

        override fun ApproverGroupMemberModel.asEntity() =
            ApproverGroupMemberEntity(
                id = id,
                groupId = groupId,
                approverId = approverId,
            )
    }
}
