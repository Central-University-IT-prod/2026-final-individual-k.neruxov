package xyz.neruxov.abtest.data.experiment.repository

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.data.rest.core.annotation.RepositoryRestResource
import xyz.neruxov.abtest.data.experiment.dao.ExperimentMetricEntity
import xyz.neruxov.abtest.data.experiment.dao.ExperimentMetricId
import java.util.UUID

@RepositoryRestResource(exported = false)
interface ExperimentMetricRepository : JpaRepository<ExperimentMetricEntity, ExperimentMetricId> {
    fun findAllByExperimentId(
        experimentId: UUID,
    ): List<ExperimentMetricEntity>

    fun findAllByExperimentIdIn(
        experimentIds: Collection<UUID>,
    ): List<ExperimentMetricEntity>

    fun deleteAllByExperimentId(
        experimentId: UUID,
    )

    @Query(
        value = """
            select exists (
                select 1
                from experiment_metrics em
                join experiments e on e.id = em.experiment_id
                where lower(em.metric_key) = lower(:metricKey)
                  and e.status in (:statuses)
            )
        """,
        nativeQuery = true,
    )
    fun existsMetricReferenceInStatuses(
        @Param("metricKey") metricKey: String,
        @Param("statuses") statuses: Collection<String>,
    ): Boolean
}
