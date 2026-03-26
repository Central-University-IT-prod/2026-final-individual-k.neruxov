package xyz.neruxov.abtest.data.conflictresolutionaudit.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.conflictresolutionaudit.dao.ConflictResolutionAuditEntity
import java.util.UUID

@RepositoryRestResource(exported = false)
interface ConflictResolutionAuditRepository : JpaRepository<ConflictResolutionAuditEntity, UUID>
