package xyz.neruxov.abtest.data.experiment.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.experiment.dao.ExperimentGuardrailEntity
import java.util.UUID

@RepositoryRestResource(exported = false)
interface ExperimentGuardrailRepository : JpaRepository<ExperimentGuardrailEntity, UUID> {
    fun findAllByExperimentIdOrderByIdAsc(
        experimentId: UUID,
    ): List<ExperimentGuardrailEntity>

    fun findAllByExperimentIdIn(
        experimentIds: Collection<UUID>,
    ): List<ExperimentGuardrailEntity>

    fun deleteAllByExperimentId(
        experimentId: UUID,
    )
}
