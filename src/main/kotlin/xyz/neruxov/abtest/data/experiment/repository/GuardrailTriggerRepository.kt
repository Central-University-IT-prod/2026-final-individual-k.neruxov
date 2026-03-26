package xyz.neruxov.abtest.data.experiment.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.experiment.dao.GuardrailTriggerEntity
import java.util.UUID

@RepositoryRestResource(exported = false)
interface GuardrailTriggerRepository : JpaRepository<GuardrailTriggerEntity, UUID> {
    fun findAllByExperimentIdOrderByTriggeredAtDesc(
        experimentId: UUID,
    ): List<GuardrailTriggerEntity>

    fun findAllByExperimentIdIn(
        experimentIds: Collection<UUID>,
    ): List<GuardrailTriggerEntity>
}
