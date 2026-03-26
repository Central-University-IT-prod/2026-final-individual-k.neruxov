package xyz.neruxov.abtest.data.approvergroup.dao

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.Table
import xyz.neruxov.abtest.data.approvergroup.model.ApproverGroupModel
import xyz.neruxov.abtest.util.model.EntityConverter
import java.util.UUID

@Entity
@Table(name = "approver_groups")
data class ApproverGroupEntity(
    @Id
    @GeneratedValue
    val id: UUID? = null,
    @Column(name = "experimenter_id", nullable = false, unique = true)
    val experimenterId: UUID,
    @Column(name = "min_approvals", nullable = false)
    var minApprovals: Int,
) {
    companion object : EntityConverter<ApproverGroupModel, ApproverGroupEntity> {
        override fun ApproverGroupEntity.asModel() =
            ApproverGroupModel(
                id = id,
                experimenterId = experimenterId,
                minApprovals = minApprovals,
            )

        override fun ApproverGroupModel.asEntity() =
            ApproverGroupEntity(
                id = id,
                experimenterId = experimenterId,
                minApprovals = minApprovals,
            )
    }
}
