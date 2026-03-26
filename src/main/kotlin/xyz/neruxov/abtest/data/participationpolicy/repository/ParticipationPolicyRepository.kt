package xyz.neruxov.abtest.data.participationpolicy.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.participationpolicy.dao.ParticipationPolicyEntity

@RepositoryRestResource(exported = false)
interface ParticipationPolicyRepository : JpaRepository<ParticipationPolicyEntity, Int>
