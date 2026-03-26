package xyz.neruxov.abtest.data.experiment.repository

import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.experiment.dao.ExperimentEntity
import xyz.neruxov.abtest.data.experiment.enum.ExperimentStatus
import java.util.Optional
import java.util.UUID

@RepositoryRestResource(exported = false)
interface ExperimentRepository :
    JpaRepository<ExperimentEntity, UUID>,
    JpaSpecificationExecutor<ExperimentEntity> {
    fun existsByFlagKeyIgnoreCaseAndStatusIn(
        flagKey: String,
        statuses: Collection<ExperimentStatus>,
    ): Boolean

    fun findAllByStatusIn(
        statuses: Collection<ExperimentStatus>,
    ): List<ExperimentEntity>

    fun findAllByStatusAndFlagKeyIn(
        status: ExperimentStatus,
        flagKeys: Collection<String>,
    ): List<ExperimentEntity>

    fun findByStatusAndFlagKey(
        status: ExperimentStatus,
        flagKey: String,
    ): ExperimentEntity?

    @Query(
        value = """
            select e.*
            from experiments e
            where e.status = 'RUNNING'
              and exists (
                  select 1
                  from experiment_guardrails g
                  where g.experiment_id = e.id
              )
        """,
        nativeQuery = true,
    )
    fun findAllRunningWithGuardrails(): List<ExperimentEntity>

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from ExperimentEntity e where e.id = :id")
    fun findByIdForUpdate(
        id: UUID,
    ): Optional<ExperimentEntity>
}
