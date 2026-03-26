package xyz.neruxov.abtest.data.experiment.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.experiment.dao.ExperimentVariantEntity
import java.util.UUID

@RepositoryRestResource(exported = false)
interface ExperimentVariantRepository : JpaRepository<ExperimentVariantEntity, UUID> {
    fun findAllByExperimentIdOrderByNameAsc(
        experimentId: UUID,
    ): List<ExperimentVariantEntity>

    fun findAllByExperimentIdIn(
        experimentIds: Collection<UUID>,
    ): List<ExperimentVariantEntity>

    fun deleteAllByExperimentId(
        experimentId: UUID,
    )
}
