package xyz.neruxov.abtest.data.approvergroup.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.approvergroup.dao.ApproverGroupMemberEntity
import java.util.UUID

@RepositoryRestResource(exported = false)
interface ApproverGroupMemberRepository : JpaRepository<ApproverGroupMemberEntity, UUID> {
    fun findAllByGroupId(
        groupId: UUID,
    ): List<ApproverGroupMemberEntity>

    @Modifying
    fun deleteAllByGroupId(
        groupId: UUID,
    )
}
