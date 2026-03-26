package xyz.neruxov.abtest.data.approvergroup.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.approvergroup.dao.ApproverGroupEntity
import java.util.UUID

@RepositoryRestResource(exported = false)
interface ApproverGroupRepository : JpaRepository<ApproverGroupEntity, UUID> {
    fun findByExperimenterId(
        experimenterId: UUID,
    ): ApproverGroupEntity?
}
