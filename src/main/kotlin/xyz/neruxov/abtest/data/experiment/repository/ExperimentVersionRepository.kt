package xyz.neruxov.abtest.data.experiment.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.experiment.dao.ExperimentVersionEntity
import java.util.UUID

@RepositoryRestResource(exported = false)
interface ExperimentVersionRepository : JpaRepository<ExperimentVersionEntity, UUID> {
    fun findAllByExperimentIdOrderByVersionDesc(
        experimentId: UUID,
    ): List<ExperimentVersionEntity>
}
